package com.example.philosopherservice;

import jakarta.annotation.PreDestroy;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.concurrent.ThreadLocalRandom;

@Component
public class CyclePhilosophe {
    private static final int DELAI_MIN_SECONDES = 5;
    private static final int DELAI_MAX_SECONDES = 10;

    private record Instantane(Etat etat, long finMs) {}

    private final MoniteurClient moniteur;
    private volatile Instantane courant = new Instantane(Etat.PENSE, 0);
    private Thread thread;

    public CyclePhilosophe(MoniteurClient moniteur) {
        this.moniteur = moniteur;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void demarrer() {
        thread = new Thread(this::boucle, "cycle-philosophe");
        thread.setDaemon(true);
        thread.start();
    }

    @PreDestroy
    public void arreter() {
        if (thread != null) thread.interrupt();
    }

    public EtatDto etat() {
        Instantane s = courant;
        long delai = s.finMs() == 0 ? 0 : Math.max(0, (s.finMs() - System.currentTimeMillis() + 999) / 1000);
        return new EtatDto(s.etat(), delai);
    }

    private void boucle() {
        try {
            while (!Thread.currentThread().isInterrupted()) {
                long duree = dureeAleatoireMs();
                entrer(Etat.PENSE, TypeEvenement.PENSER, duree);
                Thread.sleep(duree);

                entrer(Etat.ATTENTE, TypeEvenement.MANGER_ATTENTE, 0);
                int fourchettes = 0;
                while (fourchettes < 2) {
                    if (moniteur.prendreFourchette()) fourchettes++;
                    else Thread.sleep(1000);
                }

                duree = dureeAleatoireMs();
                entrer(Etat.MANGE, TypeEvenement.MANGER, duree);
                Thread.sleep(duree);
                moniteur.rendreFourchettes(2);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void entrer(Etat etat, TypeEvenement evenement, long dureeMs) {
        courant = new Instantane(etat, dureeMs == 0 ? 0 : System.currentTimeMillis() + dureeMs);
        moniteur.signaler(evenement);
    }

    private long dureeAleatoireMs() {
        return ThreadLocalRandom.current().nextInt(DELAI_MIN_SECONDES, DELAI_MAX_SECONDES) * 1000L;
    }
}
