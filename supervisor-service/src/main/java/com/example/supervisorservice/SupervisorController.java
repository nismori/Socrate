package com.example.supervisorservice;

import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongSupplier;

@RestController
public class SupervisorController {

    private int nb_philosophers=0;
    private List<Boolean> forks = new ArrayList<>();


    @PostMapping("/register")
    public synchronized int register(){
        this.nb_philosophers++;
        this.forks.add(true);
        System.out.println("Registered philosopher " + this.nb_philosophers
                + ". Total forks: " + this.forks.size()
                + ". Available forks: " + this.forks.stream().filter(Boolean::booleanValue).count());
        return this.nb_philosophers;
    }

    @PostMapping("/take-forks")
    public synchronized boolean takeForks(@RequestParam("philosopher_id") int philosopherId) {
        int totalForks = this.forks.size();
        System.out.println("Philosopher " + philosopherId
                + " is trying to take forks. Total forks: " + totalForks);
        if (philosopherId < 1 || philosopherId > totalForks) {
            printAvailableForks();
            return false;
        }
        if(this.forks.size() < 2){
            System.out.println("Not enough forks available for philosopher " + philosopherId);
            printAvailableForks();
            return false;
        }
        int leftFork = philosopherId - 1;
        int rightFork = philosopherId % totalForks;
        System.out.println(this.forks);
        if (this.forks.get(leftFork) && this.forks.get(rightFork)) {
            this.forks.set(leftFork, false);
            this.forks.set(rightFork, false);
            System.out.println("Philosopher " + philosopherId
                    + " took fork " + (leftFork + 1) + " and fork " + (rightFork + 1));
            printAvailableForks();
            return true;
        }
        printAvailableForks();
        return false;
    }

    @PostMapping("/return-forks")
    public synchronized void returnForks(@RequestParam("philosopher_id") int philosopherId) {
        int totalForks = this.forks.size();
        if (philosopherId < 1 || philosopherId > totalForks) {
            System.out.println("Invalid philosopher id " + philosopherId + " cannot return forks");
            printAvailableForks();
            return;
        }
        int leftFork = philosopherId - 1;
        int rightFork = philosopherId % totalForks;
        this.forks.set(leftFork, true);
        this.forks.set(rightFork, true);
        System.out.println("Philosopher " + philosopherId
                + " returned fork " + (leftFork + 1) + " and fork " + (rightFork + 1));
        printAvailableForks();
        System.out.println(this.forks);
    }

    private void printAvailableForks() {
        long available = this.forks.stream().filter(Boolean::booleanValue).count();
        System.out.println("Available forks: " + available + " / " + this.forks.size());
    }

}
