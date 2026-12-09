package com.example.philosopherservice;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

@Component
public class CyclePhilosophe {
    private static final Logger log = LoggerFactory.getLogger(CyclePhilosophe.class);
    private static final long ATTENTE_REESSAI_MS = 500;
    private static final int DELAI_MIN_SECONDES = 5;
    private static final int DELAI_MAX_SECONDES = 10;

    private record Instantane(TypeEvenement type, long finMs) {}

    private final MoniteurClient moniteur;
    private final ProtocoleJetons protocole;
    private final SuperviseurClient superviseur;
    private final String mode;   // gate | naif | paire | jetons
    private final int id;
    private final PairsClient pairs;
    private volatile Instantane courant = new Instantane(TypeEvenement.DONE, 0);
    private Thread thread;

    public CyclePhilosophe(MoniteurClient moniteur, ProtocoleJetons protocole,
                           SuperviseurClient superviseur, PairsClient pairs,
                           @Value("${philosophe.mode:jetons}") String mode,
                           @Value("${philosophe.id}") int id) {
        this.moniteur = moniteur; this.protocole = protocole; this.superviseur = superviseur;
        this.mode = mode; this.id = id; this.pairs = pairs;
        if (!Set.of("gate", "naif", "paire", "jetons").contains(mode))
            throw new IllegalArgumentException("philosophe.mode doit valoir gate, naif, paire ou jetons : " + mode);
        log.info("P{} demarre en mode {}", id, mode);
    }


    @EventListener(ApplicationReadyEvent.class)
    public void demarrer() {
        thread = new Thread(this::boucle, "cycle-philosophe");
        thread.setDaemon(true);
        thread.start();
    }

    @PreDestroy
    public void arreter() { if (thread != null) thread.interrupt(); }

    public EtatDto etat() {
        Instantane s = courant;
        long delai = s.finMs() == 0 ? 0 : Math.max(0, (s.finMs() - System.currentTimeMillis() + 999) / 1000);
        return new EtatDto(s.type(), delai);
    }

    private void boucle() {
        try {
            if (mode.equals("jetons")) protocole.initialiser();
            while (!Thread.currentThread().isInterrupted()) {
                long duree = dureeAleatoireMs();
                entrer(TypeEvenement.DONE, duree);
                Thread.sleep(duree);

                entrer(TypeEvenement.HUNGRY, 0);
                obtenirFourchettes();

                duree = dureeAleatoireMs();
                entrer(TypeEvenement.EATING, duree);
                Thread.sleep(duree);
                rendreFourchettes();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void obtenirFourchettes() throws InterruptedException {
        int gauche = id, droite = (id + 1) % pairs.nombre();
        switch (mode) {
            case "gate" -> { }                                   // partie 1 : rien à partager
            case "naif" -> {                                     // partie 2 : peut s'interbloquer
                prendreNaif(gauche);
                log.info("P{} a F{}, attend F{}", id, gauche, droite);
                prendreNaif(droite);
            }
            case "paire" -> {                                    // parties 3.1 / 3.2
                boolean manger = false;
                while (!manger && !Thread.currentThread().isInterrupted()) {
                    if (moniteur.prendreFourchette()) {
                        manger = true;
                    } else {
                        System.out.println("Philosopher is waiting to take forks...");
                        Thread.sleep(1000);
                    }
                }
            }
            default -> { while (pairs.nombre() < 2) Thread.sleep(ATTENTE_REESSAI_MS); protocole.demander(); protocole.attendreFourchettes(); } // partie 3.3
        }    }

    // partie 2 : 1) demander si libre, 2) si oui, demander la fourchette
    private void prendreNaif(int f) throws InterruptedException {
        while (!(superviseur.estLibre(f) && superviseur.prendre(f))) Thread.sleep(ATTENTE_REESSAI_MS);
    }

    private void rendreFourchettes() {
        switch (mode) {
            case "gate" -> { }
            case "naif" -> { superviseur.liberer(id); superviseur.liberer((id + 1) % pairs.nombre()); }
            case "paire" -> moniteur.rendreFourchettes();
            default -> protocole.liberer();
        }
    }

    private void entrer(TypeEvenement type, long dureeMs) {
        courant = new Instantane(type, dureeMs == 0 ? 0 : System.currentTimeMillis() + dureeMs);
        moniteur.signaler(type);
    }

    private long dureeAleatoireMs() {
        return ThreadLocalRandom.current().nextInt(DELAI_MIN_SECONDES, DELAI_MAX_SECONDES) * 1000L;
    }
}
