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

    private record Instantane(TypeEvenement type, long finMs) {
    }

    private final MoniteurClient moniteur;
    private final ProtocoleJetons protocole; // [P5]
    private volatile Instantane courant = new Instantane(TypeEvenement.PENSER, 0);
    private Thread thread;

    public CyclePhilosophe(MoniteurClient moniteur, ProtocoleJetons protocole) {
        this.moniteur = moniteur;
        this.protocole = protocole; // [P5]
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
        return new EtatDto(s.type(), delai);
    }

    private void boucle() {
        try {
            while (!Thread.currentThread().isInterrupted()) {
                long duree = dureeAleatoireMs();
                entrer(TypeEvenement.PENSER, duree);
                Thread.sleep(duree);

                entrer(TypeEvenement.MANGER_ATTENTE, 0);
                protocole.demander();            // [P5] diffuse la demande horodatée
                protocole.attendreFourchettes(); // [P5] bloque jusqu'aux 2 jetons

                duree = dureeAleatoireMs();
                entrer(TypeEvenement.MANGER, duree);
                Thread.sleep(duree);
                protocole.liberer();             // [P5] fait circuler les jetons
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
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