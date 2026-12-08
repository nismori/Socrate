package com.example.philosopherservice;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.scheduling.annotation.Scheduled;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// Exclusion mutuelle distribuée par jetons (partie 3.3)
@Component
public class ProtocoleJetons {

    private static final Logger log = LoggerFactory.getLogger(ProtocoleJetons.class);

    // priorité : plus petite horloge, puis plus petit id
    static final Comparator<Demande> PRIORITE =
            Comparator.comparingLong(Demande::horloge).thenComparingInt(Demande::id);

    // un jeton à envoyer à quelqu'un
    private record Transfert(int destinataire, Jeton jeton) {
    }

    private final int id;
    private final long session = System.currentTimeMillis();
    private final long delaiRetransmissionMs;
    private final HorlogeLogique horloge;
    private final PairsClient pairs;

    // état partagé -> toujours sous verrou
    private final Object verrou = new Object();
    private final TreeSet<Integer> jetons = new TreeSet<>();        // jetons possédés
    private final Map<Integer, Long> versions = new HashMap<>();    // fourchette -> dernière version vue
    private final Map<Integer, Demande> demandes = new HashMap<>(); // id -> demande mémorisée
    private final Map<Integer, Long> liberees = new HashMap<>();    // id -> horloge dernière libération
    private final Map<Integer, Long> sessions = new HashMap<>();
    private Demande maDemande;                                      // null = pas faim
    private boolean mange;                                          // [P5]

    // jetons non livrés (réessai périodique)
    private final ConcurrentLinkedQueue<Transfert> enAttente = new ConcurrentLinkedQueue<>();
    private final java.util.concurrent.ExecutorService envois = java.util.concurrent.Executors.newSingleThreadExecutor();

    public ProtocoleJetons(@Value("${philosophe.id}") int id,
                           @Value("${philosophe.retransmission-ms:5000}") long delaiRetransmissionMs,
                           HorlogeLogique horloge,
                           PairsClient pairs) {
        this.id = id;
        this.delaiRetransmissionMs = delaiRetransmissionMs;
        this.horloge = horloge;
        this.pairs = pairs;
    }
    public void initialiser() {
        long versionMax = 0, horlogeMax = 0;
        boolean ailleurs = false;
        for (int pair = 0; pair < pairs.nombre(); pair++) {
            if (pair == id) continue;
            Optional<EtatJeton> e = pairs.interrogerJeton(pair, id);
            if (e.isPresent()) {
                versionMax = Math.max(versionMax, e.get().version());
                horlogeMax = Math.max(horlogeMax, e.get().horloge());
                ailleurs |= e.get().possede();
            }
        }
        horloge.recevoir(horlogeMax);
        synchronized (verrou) {
            versions.merge(id, versionMax, Math::max);
            if (!ailleurs) jetons.add(id);   // pas de jeton en double
        }
        log.info("P{} DEMARRE : jeton F{} {}", id, id, ailleurs ? "deja chez un pair" : "cree");
    }

    public EtatJeton etatJeton(int f) {
        synchronized (verrou) {
            return new EtatJeton(jetons.contains(f), versions.getOrDefault(f, 0L), horloge.valeur());
        }
    }

    private boolean sessionAJour(Demande d) {   // un pair a redémarré -> on oublie son passé
        long connue = sessions.getOrDefault(d.id(), -1L);
        if (d.session() < connue) return false;
        if (d.session() > connue) {
            sessions.put(d.id(), d.session());
            liberees.remove(d.id());
            demandes.remove(d.id());
        }
        return true;
    }

    // ---------- règle d'attribution (point 7) ----------

    // 2 fourchettes distinctes au hasard, triées
    int[] choisirFourchettes() {
        int a = ThreadLocalRandom.current().nextInt(pairs.nombre());
        int b = ThreadLocalRandom.current().nextInt(pairs.nombre()- 1);
        if (b >= a) {
            b++;
        }
        return new int[]{Math.min(a, b), Math.max(a, b)};
    }

    // ---------- côté philosophe ----------

    public Demande demander() {
        int[] f = choisirFourchettes();
        return demander(f[0], f[1]);
    }

    public Demande demander(int f1, int f2) {
        Demande d;
        synchronized (verrou) {
            d = new Demande(id, session, horloge.tick(), f1, f2);
            maDemande = d;
        }
        log.info("[H={}] P{} DEMANDE F{} F{}", d.horloge(), id, d.f1(), d.f2());
        envois.execute(() -> pairs.diffuserDemande(d));
        distribuer();
        return d;
    }

    // [P5] bloque jusqu'aux 2 jetons, retransmet si trop long (point 9)
    public void attendreFourchettes() throws InterruptedException {
        while (true) {
            Demande d;
            synchronized (verrou) {
                d = maDemande;
                long fin = System.currentTimeMillis() + delaiRetransmissionMs;
                while (!aMesDeuxJetons() && System.currentTimeMillis() < fin) {
                    verrou.wait(Math.max(1, fin - System.currentTimeMillis()));
                }
                if (aMesDeuxJetons()) {
                    mange = true;
                    log.info("[H={}] P{} MANGE F{} F{}", horloge.valeur(), id, d.f1(), d.f2());
                    return;
                }
            }
            log.info("[H={}] P{} RETRANSMET sa demande", horloge.valeur(), id);
            envois.execute(() -> pairs.diffuserDemande(d)); // même horloge -> même priorité
            }
    }

    // [P5] fin du repas
    public void liberer() {
        Demande d;
        synchronized (verrou) {
            mange = false;
            d = maDemande;
            maDemande = null;
        }
        log.info("[H={}] P{} LIBERE F{} F{}", horloge.tick(), id, d.f1(), d.f2());
        envois.execute(() -> pairs.diffuserLiberation(d));
        distribuer();
    }

    // ---------- réception ----------

    public void recevoirDemande(Demande d) {
        horloge.recevoir(d.horloge());
        synchronized (verrou) {
            if (!sessionAJour(d)) return;
            Demande connue = demandes.get(d.id());
            boolean dejaLiberee = liberees.getOrDefault(d.id(), -1L) >= d.horloge();
            boolean doublon = connue != null && connue.horloge() >= d.horloge();
            if (dejaLiberee || doublon) {
                return;
            }
            demandes.put(d.id(), d);
        }
        log.info("[H={}] P{} MEMORISE demande P{} (H={})", horloge.valeur(), id, d.id(), d.horloge());
        distribuer();
    }

    // [P5] l'autre a fini -> on oublie sa demande
    public void recevoirLiberation(Demande d) {
        horloge.recevoir(d.horloge());
        synchronized (verrou) {
            if (!sessionAJour(d)) return;
            liberees.merge(d.id(), d.horloge(), Math::max);
            Demande connue = demandes.get(d.id());
            if (connue != null && connue.horloge() <= d.horloge()) {
                demandes.remove(d.id());
            }
        }
        distribuer();
    }

    public void recevoirJeton(Jeton j) {
        horloge.recevoir(j.horloge());
        synchronized (verrou) {
            if (j.version() <= versions.getOrDefault(j.fourchette(), -1L)) {
                return; // doublon
            }
            versions.put(j.fourchette(), j.version());
            jetons.add(j.fourchette());
            verrou.notifyAll(); // réveille attendreFourchettes()
        }
        log.info("[H={}] P{} RECOIT F{} de P{}", horloge.valeur(), id, j.fourchette(), j.expediteur());
        distribuer();
    }

    // ---------- transfert des jetons ----------

    // chaque jeton -> demande la plus prioritaire qui en a besoin
    // décision sous verrou, envoi HTTP hors verrou (sinon blocage croisé)
    private void distribuer() {
        List<Transfert> aEnvoyer = new ArrayList<>();
        synchronized (verrou) {
            for (Integer f : new ArrayList<>(jetons)) {
                if (mange && maDemande.concerne(f)) { // [P5]
                    continue; // en train de manger avec
                }
                Optional<Demande> meilleure = candidats(f).stream().min(PRIORITE);
                if (meilleure.isEmpty() || meilleure.get().id() == id) {
                    continue; // personne, ou moi
                }
                jetons.remove(f);
                long version = versions.get(f) + 1;
                versions.put(f, version);
                Jeton jeton = new Jeton(f, version, id, horloge.tick());
                aEnvoyer.add(new Transfert(meilleure.get().id(), jeton));
            }
        }
        for (Transfert t : aEnvoyer) {
            envois.execute(() -> envoyer(t));        }
    }

    // demandes en cours (moi compris) qui veulent f
    private List<Demande> candidats(int f) {
        List<Demande> liste = new ArrayList<>();
        for (Demande d : demandes.values()) {
            if (d.concerne(f)) {
                liste.add(d);
            }
        }
        if (maDemande != null && maDemande.concerne(f)) {
            liste.add(maDemande);
        }
        return liste;
    }

    private void envoyer(Transfert t) {
        try {
            pairs.envoyerJeton(t.destinataire(), t.jeton());
            log.info("[H={}] P{} ENVOIE F{} a P{}", t.jeton().horloge(), id, t.jeton().fourchette(), t.destinataire());
        } catch (RuntimeException e) {
            log.warn("P{} echec envoi F{} a P{}", id, t.jeton().fourchette(), t.destinataire());
            enAttente.add(t);
        }
    }
    // [P9] réessai : même jeton, même version
    @Scheduled(fixedDelayString = "${philosophe.retransmission-ms:5000}")
    public void retransmettreJetons() {
        int nb = enAttente.size();
        for (int i = 0; i < nb; i++) {
            Transfert t = enAttente.poll();
            if (t != null) {
                envois.execute(() -> envoyer(t));
            }
        }
    }
    // [P5]
    private boolean aMesDeuxJetons() {
        return maDemande != null && jetons.contains(maDemande.f1()) && jetons.contains(maDemande.f2());
    }
}