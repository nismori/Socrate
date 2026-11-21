package com.example.supervisorservice;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SupervisorControllerTests {

    @Test
    void registrationAddsOneForkAndReturnsSequentialIds() {
        SupervisorController supervisor = new SupervisorController();

        assertEquals(1, supervisor.register());
        assertEquals(2, supervisor.register());

        assertTrue(supervisor.takeForks(1));
        assertFalse(supervisor.takeForks(2));
    }

    @Test
    void philosopherCanTakeItsAdjacentForks() {
        SupervisorController supervisor = new SupervisorController();
        supervisor.register();
        supervisor.register();

        assertTrue(supervisor.takeForks(1));
        assertFalse(supervisor.takeForks(1));
        assertFalse(supervisor.takeForks(2));
    }

    @Test
    void returnMakesForksAvailableAgain() {
        SupervisorController supervisor = new SupervisorController();
        supervisor.register();
        supervisor.register();

        assertTrue(supervisor.takeForks(1));
        supervisor.returnForks(1);

        assertTrue(supervisor.takeForks(2));
    }

    @Test
    void repeatedReturnIsSafe() {
        SupervisorController supervisor = new SupervisorController();
        supervisor.register();
        supervisor.register();

        assertTrue(supervisor.takeForks(1));
        supervisor.returnForks(1);
        supervisor.returnForks(1);

        assertTrue(supervisor.takeForks(1));
    }

    @Test
    void invalidIdsCannotTakeOrReturnForks() {
        SupervisorController supervisor = new SupervisorController();
        supervisor.register();
        supervisor.register();

        assertFalse(supervisor.takeForks(0));
        assertFalse(supervisor.takeForks(3));
        supervisor.returnForks(0);
        supervisor.returnForks(3);

        assertTrue(supervisor.takeForks(1));
    }

    @Test
    void threePhilosophersUseTheirLeftAndRightFork() {
        SupervisorController supervisor = new SupervisorController();
        supervisor.register();
        supervisor.register();
        supervisor.register();

        assertTrue(supervisor.takeForks(3));
        assertFalse(supervisor.takeForks(1));
        assertFalse(supervisor.takeForks(2));

        supervisor.returnForks(3);
        assertTrue(supervisor.takeForks(1));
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
            int philosopherId = i % 2 + 1;
            Thread thread = new Thread(() -> {
                try {
                    start.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
                if (supervisor.takeForks(philosopherId)) {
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
