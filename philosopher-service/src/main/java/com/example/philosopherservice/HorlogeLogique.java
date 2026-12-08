package com.example.philosopherservice;

import org.springframework.stereotype.Component;
import java.util.concurrent.atomic.AtomicLong;

// Horloge de Lamport
@Component
public class HorlogeLogique {

    private final AtomicLong valeur = new AtomicLong();

    // événement local : +1
    public long tick() {
        return valeur.incrementAndGet();
    }

    // réception : max(local, reçu) + 1
    public long recevoir(long horlogeRecue) {
        return valeur.updateAndGet(locale -> Math.max(locale, horlogeRecue) + 1);
    }

    public long valeur() {
        return valeur.get();
    }
}