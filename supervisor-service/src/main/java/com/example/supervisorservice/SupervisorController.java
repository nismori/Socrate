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
        this.forks.add(true);
        System.out.println("Registered philosopher " + this.nb_philosophers
                + ". Total forks: " + this.forks.size()
                + ". Available forks: " + this.forks.stream().filter(Boolean::booleanValue).count());
        this.nb_philosophers++;
        return this.nb_philosophers-1;
    }

    @PostMapping("/take-forks")
    public synchronized List<Integer> takeForks(@RequestParam("philosopher_id") int philosopherId) {
        int totalForks = this.forks.size();
        System.out.println("Philosopher " + philosopherId
                + " is trying to take forks. Total forks: " + totalForks);
        if (philosopherId < 0 || philosopherId >= totalForks) {
            System.out.println("Invalid philosopher id " + philosopherId);
            printAvailableForks();
            return List.of();
        }
        if(this.forks.size() < 2){
            System.out.println("Not enough forks available for philosopher " + philosopherId);
            printAvailableForks();
            return List.of();
        }
        int leftFork = (philosopherId);
        int rightFork = (philosopherId+1) % totalForks;
        System.out.println("Philosopher " + philosopherId + " wants to take fork " + leftFork + " and fork " + rightFork);
        System.out.println(this.forks);
        if (this.forks.get(leftFork) && this.forks.get(rightFork)) {
            this.forks.set(leftFork, false);
            this.forks.set(rightFork, false);
            System.out.println("Philosopher " + philosopherId
                    + " took fork " + (leftFork) + " and fork " + (rightFork));
            printAvailableForks();
            return List.of(leftFork, rightFork);
        }
        printAvailableForks();
        return List.of();
    }

    @PostMapping("/return-forks")
    public synchronized void returnForks(@RequestParam("list_of_forks") List<Integer> forks) {
        for (Integer fork : forks) {
            if (fork < 0 || fork >= this.forks.size()) {
                System.out.println("Invalid fork id " + fork + " cannot be returned");
                printAvailableForks();
                return;
            }
            this.forks.set(fork, true);
        }
        System.out.println("Returned forks: " + forks);
        printAvailableForks();
    }
    

    private void printAvailableForks() {
        long available = this.forks.stream().filter(Boolean::booleanValue).count();
        System.out.println("Available forks: " + available + " / " + this.forks.size());
        System.out.println("Forks status: " + this.forks);
    }

}
