package com.example.supervisorservice;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Philosophe i : fourchettes i et (i+1) % N ; takeForks renvoie les fourchettes prises, ou une liste vide si refus
class SupervisorControllerTests {

    @Test
    void registrationAddsOneForkAndReturnsSequentialIds() {
        SupervisorController supervisor = new SupervisorController();

        assertEquals(0, supervisor.register());
        assertEquals(1, supervisor.register());

        assertEquals(List.of(0, 1), supervisor.takeForks(0));
        assertTrue(supervisor.takeForks(1).isEmpty());
    }

    @Test
    void lonePhilosopherCannotEat() {
        SupervisorController supervisor = new SupervisorController();
        supervisor.register();

        assertTrue(supervisor.takeForks(0).isEmpty());
    }

    @Test
    void philosopherCanTakeItsAdjacentForks() {
        SupervisorController supervisor = new SupervisorController();
        supervisor.register();
        supervisor.register();

        assertEquals(List.of(0, 1), supervisor.takeForks(0));
        assertTrue(supervisor.takeForks(0).isEmpty());
        assertTrue(supervisor.takeForks(1).isEmpty());
    }

    @Test
    void returnMakesForksAvailableAgain() {
        SupervisorController supervisor = new SupervisorController();
        supervisor.register();
        supervisor.register();

        assertEquals(List.of(0, 1), supervisor.takeForks(0));
        supervisor.returnForks(List.of(0, 1));

        assertEquals(List.of(1, 0), supervisor.takeForks(1));
    }

    @Test
    void repeatedReturnIsSafe() {
        SupervisorController supervisor = new SupervisorController();
        supervisor.register();
        supervisor.register();

        assertEquals(List.of(0, 1), supervisor.takeForks(0));
        supervisor.returnForks(List.of(0, 1));
        supervisor.returnForks(List.of(0, 1));

        assertEquals(List.of(0, 1), supervisor.takeForks(0));
    }

    @Test
    void invalidIdsCannotTakeOrReturnForks() {
        SupervisorController supervisor = new SupervisorController();
        supervisor.register();
        supervisor.register();

        assertTrue(supervisor.takeForks(-1).isEmpty());
        assertTrue(supervisor.takeForks(2).isEmpty());
        supervisor.returnForks(List.of(-1));
        supervisor.returnForks(List.of(2));

        assertEquals(List.of(0, 1), supervisor.takeForks(0));
    }

    @Test
    void threePhilosophersUseTheirLeftAndRightFork() {
        SupervisorController supervisor = new SupervisorController();
        supervisor.register();
        supervisor.register();
        supervisor.register();

        assertEquals(List.of(2, 0), supervisor.takeForks(2));
        assertTrue(supervisor.takeForks(0).isEmpty());
        assertTrue(supervisor.takeForks(1).isEmpty());

        supervisor.returnForks(List.of(2, 0));
        assertEquals(List.of(0, 1), supervisor.takeForks(0));
    }

    @Test
    void concurrentTakeRequestsNeverExceedOnePair() throws InterruptedException {
        SupervisorController supervisor = new SupervisorController();
        supervisor.register();
        supervisor.register();

        AtomicInteger granted = new AtomicInteger();
        CountDownLatch start = new CountDownLatch(1);
        List<Thread> threads = new ArrayList<>();

        for (int i = 0; i < 100; i++) {
            int philosopherId = i % 2;
            Thread thread = new Thread(() -> {
                try {
                    start.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
                if (!supervisor.takeForks(philosopherId).isEmpty()) {
                    granted.incrementAndGet();
                }
            });
            thread.start();
            threads.add(thread);
        }

        start.countDown();
        for (Thread thread : threads) {
            thread.join(5000);
        }

        assertEquals(1, granted.get());
    }
}
