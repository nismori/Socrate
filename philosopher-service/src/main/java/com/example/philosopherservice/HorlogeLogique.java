package com.example.philosopherservice;

import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicLong;

@Component
public class HorlogeLogique {

    private final AtomicLong valeur = new AtomicLong();

    public long tick() {
        return valeur.incrementAndGet();
    }
}
