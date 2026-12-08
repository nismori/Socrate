package com.example.supervisor_service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;

// superviseur.verrou=false -> partie 3.1, true -> partie 3.2
@Component
public class Fourchettes {
    private final int n;
    private final boolean avecVerrou;
    private final long delaiMs; // pause entre "vérifier" et "réserver"
    private final boolean[] occupee;
    private final AtomicInteger[] utilisateurs;
    private final AtomicInteger violations = new AtomicInteger();

    public Fourchettes(@Value("${superviseur.n:3}") int n,
                       @Value("${superviseur.verrou:true}") boolean avecVerrou,
                       @Value("${superviseur.delai-ms:0}") long delaiMs) {
        this.n = n; this.avecVerrou = avecVerrou; this.delaiMs = delaiMs;
        this.occupee = new boolean[n];
        this.utilisateurs = new AtomicInteger[n];
        for (int i = 0; i < n; i++) utilisateurs[i] = new AtomicInteger();
    }

    public boolean estLibre(int f)     { return executer(() -> !occupee[f]); }
    public boolean prendreUne(int f)   { return executer(() -> reserver(f)); }
    public boolean prendrePaire(int i) { return executer(() -> reserver(i, (i + 1) % n)); }
    public void liberer(int f)         { executer(() -> rendre(f)); }
    public void libererPaire(int i)    { executer(() -> rendre(i, (i + 1) % n)); }

    // section critique protégée ou non
    private boolean executer(BooleanSupplier action) {
        if (!avecVerrou) return action.getAsBoolean();
        synchronized (this) { return action.getAsBoolean(); }
    }

    private boolean reserver(int... fs) {
        for (int f : fs) if (occupee[f]) return false;   // 1. vérifier
        pause();
        for (int f : fs) {                                // 2. réserver
            occupee[f] = true;
            if (utilisateurs[f].incrementAndGet() > 1) violations.incrementAndGet();
        }
        return true;
    }

    private boolean rendre(int... fs) {
        for (int f : fs) {
            if (utilisateurs[f].get() > 0) utilisateurs[f].decrementAndGet();
            occupee[f] = false;
        }
        return true;
    }

    private void pause() {
        if (delaiMs <= 0) return;
        try { Thread.sleep(delaiMs); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    public int violations()     { return violations.get(); }
    public boolean avecVerrou() { return avecVerrou; }
    public synchronized boolean[] etat() { return occupee.clone(); }
}