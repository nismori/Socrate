package com.example.supervisor_service;

import org.junit.jupiter.api.Test;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

// Partie 2 : jeu de tests qui recense les failles de la solution naïve
class NaifTests {
    private static final int N = 3;

    @Test void faille1_interblocage() {          // chacun prend sa gauche, personne n'a la droite
        Fourchettes f = new Fourchettes(N, true, 0);
        for (int i = 0; i < N; i++) assertTrue(f.prendreUne(i));
        for (int i = 0; i < N; i++) assertFalse(f.prendreUne((i + 1) % N));
    }

    @Test void faille1_interblocage_avecDesThreads() throws Exception {
        Fourchettes f = new Fourchettes(N, true, 0);
        CyclicBarrier tousOntLeurGauche = new CyclicBarrier(N);
        AtomicInteger repas = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(N);
        for (int i = 0; i < N; i++) {
            int id = i;
            pool.submit(() -> {
                while (!(f.estLibre(id) && f.prendreUne(id))) Thread.sleep(10);
                tousOntLeurGauche.await();
                long fin = System.currentTimeMillis() + 1000;
                while (System.currentTimeMillis() < fin) {
                    if (f.estLibre((id + 1) % N) && f.prendreUne((id + 1) % N)) { repas.incrementAndGet(); return null; }
                    Thread.sleep(10);
                }
                return null;
            });
        }
        pool.shutdown();
        assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS));
        assertEquals(0, repas.get());            // personne n'a mangé en 1 s
    }

    @Test void faille2_reponseLibrePerimee() {   // "oui c'est libre" mais déjà pris ensuite
        Fourchettes f = new Fourchettes(N, true, 0);
        assertTrue(f.estLibre(0));
        assertTrue(f.estLibre(0));
        assertTrue(f.prendreUne(0));
        assertFalse(f.prendreUne(0));
    }

    @Test void faille3_unPhilosophePrendTout() { // aucun contrôle global -> famine
        Fourchettes f = new Fourchettes(N, true, 0);
        for (int k = 0; k < N; k++) assertTrue(f.prendreUne(k));
        for (int k = 0; k < N; k++) assertFalse(f.estLibre(k));
    }

    @Test void faille4_sansVerrou() throws Exception {
        Fourchettes f = new Fourchettes(N, false, 20);
        ExecutorService pool = Executors.newFixedThreadPool(10);
        CountDownLatch depart = new CountDownLatch(1);
        List<Future<Boolean>> r = new ArrayList<>();
        for (int k = 0; k < 10; k++) r.add(pool.submit(() -> { depart.await(); return f.prendreUne(0); }));
        depart.countDown();
        int ok = 0;
        for (Future<Boolean> x : r) if (x.get()) ok++;
        pool.shutdown();
        assertTrue(ok > 1);
        assertTrue(f.violations() > 0);
    }
}