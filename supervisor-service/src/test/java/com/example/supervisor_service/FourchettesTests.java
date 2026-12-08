package com.example.supervisor_service;

import org.junit.jupiter.api.Test;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

class FourchettesTests {
    private int accordees(Fourchettes f) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(20);
        CountDownLatch depart = new CountDownLatch(1);
        List<Future<Boolean>> r = new ArrayList<>();
        for (int k = 0; k < 20; k++) r.add(pool.submit(() -> { depart.await(); return f.prendrePaire(0); }));
        depart.countDown();
        int ok = 0;
        for (Future<Boolean> x : r) if (x.get()) ok++;
        pool.shutdown();
        return ok;
    }

    @Test void avecVerrou_uneSeulePaireAccordee() throws Exception {
        Fourchettes f = new Fourchettes(3, true, 20);
        assertEquals(1, accordees(f));
        assertEquals(0, f.violations());
    }

    @Test void sansVerrou_memeFourchetteDonneePlusieursFois() throws Exception {
        Fourchettes f = new Fourchettes(3, false, 20);
        assertTrue(accordees(f) > 1);
        assertTrue(f.violations() > 0);
    }

    @Test void voisins_partagentUneFourchette() {
        Fourchettes f = new Fourchettes(3, true, 0);
        assertTrue(f.prendrePaire(0));
        assertFalse(f.prendrePaire(1));
        assertFalse(f.prendrePaire(2));
    }
}