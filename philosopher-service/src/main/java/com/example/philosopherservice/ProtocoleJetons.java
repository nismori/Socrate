package com.example.philosopherservice;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ThreadLocalRandom;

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
    private final int n;
    private final long delaiRetransmissionMs;
    private final HorlogeLogique horloge;
    private final PairsClient pairs;

    // état partagé -> toujours sous verrou
    private final Object verrou = new Object();
    private final TreeSet<Integer> jetons = new TreeSet<>();        // jetons possédés
    private final Map<Integer, Long> versions = new HashMap<>();    // fourchette -> dernière version vue
    private final Map<Integer, Demande> demandes = new HashMap<>(); // id -> demande mémorisée
    private final Map<Integer, Long> liberees = new HashMap<>();    // id -> horloge dernière libération
    private Demande maDemande;                                      // null = pas faim

    // jetons non livrés (réessai au point 9)
    private final ConcurrentLinkedQueue<Transfert> enAttente = new ConcurrentLinkedQueue<>();

    public ProtocoleJetons(@Value("${philosophe.id}") int id,
                           @Value("${philosophe.retransmission-ms:5000}") long delaiRetransmissionMs,
                           HorlogeLogique horloge,
                           PairsClient pairs) {
        this.id = id;
        this.n = pairs.nombre();
        this.delaiRetransmissionMs = delaiRetransmissionMs;
        this.horloge = horloge;
        this.pairs = pairs;

        if (n < 2) {
            throw new IllegalStateException("Il faut au moins 2 philosophes");
        }

        // Pi possède Fi au départ
        jetons.add(id);
        versions.put(id, 0L);
    }

    // ---------- règle d'attribution (point 7) ----------

    // 2 fourchettes distinctes au hasard, triées
    int[] choisirFourchettes() {
        int a = ThreadLocalRandom.current().nextInt(n);
        int b = ThreadLocalRandom.current().nextInt(n - 1);
        if (b >= a) {
            b++;
        }
        return new int[]{Math.min(a, b), Math.max(a, b)};
    }

    // ---------- côté philosophe ----------

    public Demande demander() {
        int[] f = choisirFourchettes();
        Demande d;
        synchronized (verrou) {
            d = new Demande(id, horloge.tick(), f[0], f[1]);
            maDemande = d;
        }
        log.info("[H={}] P{} DEMANDE F{} F{}", d.horloge(), id, d.f1(), d.f2());
        pairs.diffuserDemande(d);
        distribuer();
        return d;
    }

    // ---------- réception ----------

    public void recevoirDemande(Demande d) {
        horloge.recevoir(d.horloge());
        synchronized (verrou) {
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
            envoyer(t);
        }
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
}