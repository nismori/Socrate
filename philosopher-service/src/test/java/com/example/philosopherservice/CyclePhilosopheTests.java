//package com.example.philosopherservice;
//
//import org.junit.jupiter.api.Test;
//
//import java.util.List;
//import java.util.concurrent.CopyOnWriteArrayList;
//import java.util.concurrent.CountDownLatch;
//import java.util.concurrent.CyclicBarrier;
//import java.util.concurrent.TimeUnit;
//import java.util.concurrent.atomic.AtomicBoolean;
//import java.util.concurrent.atomic.AtomicInteger;
//import java.util.function.BooleanSupplier;
//
//import static org.junit.jupiter.api.Assertions.assertEquals;
//import static org.junit.jupiter.api.Assertions.assertTrue;
//import static org.mockito.ArgumentMatchers.anyInt;
//import static org.mockito.Mockito.doAnswer;
//import static org.mockito.Mockito.mock;
//import static org.mockito.Mockito.timeout;
//import static org.mockito.Mockito.verify;
//import static org.mockito.Mockito.when;
//
///**
// * Tests du cycle du philosophe (vrai {@link CyclePhilosophe}, {@link MoniteurClient} simulé).
// * {@code baseline_*} doit passer ; un échec d'un test {@code faille_*} recense une faille.
// */
//class CyclePhilosopheTests {
//
//    private static CyclePhilosophe cycle(MoniteurClient moniteur, long penserMs, long mangerMs) {
//        AtomicInteger appels = new AtomicInteger();
//        return new CyclePhilosophe(moniteur) {
//            @Override
//            long dureeAleatoireMs() {
//                return appels.getAndIncrement() % 2 == 0 ? penserMs : mangerMs;
//            }
//        };
//    }
//
//    private static boolean attendre(BooleanSupplier condition, long maxMs) throws InterruptedException {
//        long limite = System.currentTimeMillis() + maxMs;
//        while (System.currentTimeMillis() < limite) {
//            if (condition.getAsBoolean()) return true;
//            Thread.sleep(10);
//        }
//        return condition.getAsBoolean();
//    }
//
//    @Test
//    void baseline_cycleNominal_prendDeuxFourchettesPuisLesRend() throws InterruptedException {
//        MoniteurClient moniteur = mock(MoniteurClient.class);
//        List<String> trace = new CopyOnWriteArrayList<>();
//        doAnswer(i -> trace.add("signaler:" + i.getArgument(0))).when(moniteur).signaler(org.mockito.ArgumentMatchers.any());
//        when(moniteur.prendreFourchette()).thenAnswer(i -> trace.add("prendre"));
//        doAnswer(i -> trace.add("rendre:" + i.getArgument(0))).when(moniteur).rendreFourchettes();
//
//        CyclePhilosophe cycle = cycle(moniteur, 10, 10);
//        cycle.demarrer();
//        try {
//            assertTrue(attendre(() -> trace.contains("rendre:2"), 3000), "cycle jamais terminé : " + trace);
//        } finally {
//            cycle.arreter();
//        }
//        assertEquals(
//                List.of("signaler:DONE", "signaler:HUNGRY", "prendre", "prendre", "signaler:EATING", "rendre:2"),
//                trace.subList(0, 6));
//    }
//
//    @Test
//    void faille_fuiteDeFourchettes_arretPendantLeRepas() throws InterruptedException {
//        MoniteurClient moniteur = mock(MoniteurClient.class);
//        when(moniteur.prendreFourchette()).thenReturn(true);
//        CountDownLatch enRepas = new CountDownLatch(1);
//        doAnswer(i -> {
//            enRepas.countDown();
//            return null;
//        }).when(moniteur).signaler(TypeEvenement.EATING);
//
//        CyclePhilosophe cycle = cycle(moniteur, 10, 60_000);
//        cycle.demarrer();
//        assertTrue(enRepas.await(3, TimeUnit.SECONDS));
//        cycle.arreter();
//
//        verify(moniteur, timeout(1000)).rendreFourchettes();
//    }
//
//    @Test
//    void faille_fuiteDeFourchettes_arretEnAttenteAvecUneFourchette() {
//        MoniteurClient moniteur = mock(MoniteurClient.class);
//        when(moniteur.prendreFourchette()).thenReturn(true, false);
//
//        CyclePhilosophe cycle = cycle(moniteur, 10, 10);
//        cycle.demarrer();
//        verify(moniteur, timeout(3000).atLeast(2)).prendreFourchette();
//        cycle.arreter();
//
//        verify(moniteur, timeout(1000)).rendreFourchettes();
//    }
//
//    /** Reproduit la logique du SupervisorController : 2 fourchettes anonymes. */
//    private static final class SuperviseurFactice {
//        private int fourchettes = 2;
//
//        synchronized boolean prendre() {
//            if (fourchettes > 0) {
//                fourchettes--;
//                return true;
//            }
//            return false;
//        }
//
//        synchronized void rendre(int nb) {
//            fourchettes += nb;
//        }
//    }
//
//    private static final class Convive {
//        final MoniteurClient client = mock(MoniteurClient.class);
//        final CountDownLatch aMange = new CountDownLatch(1);
//        private final AtomicBoolean premierePrise = new AtomicBoolean(true);
//
//        Convive(SuperviseurFactice superviseur, CyclicBarrier barriere) {
//            when(client.prendreFourchette()).thenAnswer(i -> {
//                boolean obtenue = superviseur.prendre();
//                if (obtenue && premierePrise.getAndSet(false)) {
//                    barriere.await(2, TimeUnit.SECONDS);
//                }
//                return obtenue;
//            });
//            doAnswer(i -> {
//                superviseur.rendre(i.getArgument(0));
//                return null;
//            }).when(client).rendreFourchettes();
//            doAnswer(i -> {
//                aMange.countDown();
//                return null;
//            }).when(client).signaler(TypeEvenement.EATING);
//        }
//    }
//
//    @Test
//    void faille_interblocage_deuxPhilosophesUneFourchetteChacun() throws InterruptedException {
//        SuperviseurFactice superviseur = new SuperviseurFactice();
//        CyclicBarrier chacunTientUneFourchette = new CyclicBarrier(2);
//        Convive a = new Convive(superviseur, chacunTientUneFourchette);
//        Convive b = new Convive(superviseur, chacunTientUneFourchette);
//        CyclePhilosophe cycleA = cycle(a.client, 10, 10);
//        CyclePhilosophe cycleB = cycle(b.client, 10, 10);
//
//        cycleA.demarrer();
//        cycleB.demarrer();
//        try {
//            boolean tousDeuxOntMange = a.aMange.await(3, TimeUnit.SECONDS) && b.aMange.await(3, TimeUnit.SECONDS);
//            assertTrue(tousDeuxOntMange,
//                    "interblocage : chacun tient 1 fourchette et attend indéfiniment la 2e (prise non atomique, tenue pendant l'attente)");
//        } finally {
//            cycleA.arreter();
//            cycleB.arreter();
//        }
//    }
//}
