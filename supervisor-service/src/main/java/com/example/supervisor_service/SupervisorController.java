package com.example.supervisor_service;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SupervisorController {
    private int nb_forks = 2;

    @GetMapping("/take-fork")
    public synchronized boolean takeFork() {
        if (nb_forks > 0) {
            nb_forks--;
            return true; // Fork granted
        }
        return false; // No forks available
    }

    @PostMapping("/return-fork")
    public synchronized void returnFork(@RequestBody int nb) {
        System.out.println("=== RETURN FORK ENDPOINT WAS CALLED ===");
        nb_forks += nb;
    }


}
