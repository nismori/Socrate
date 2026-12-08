package com.example.philosopherservice;

// Demande de 2 fourchettes (sert aussi de message de libération)
public record Demande(int id, long session, long horloge, int f1, int f2) {
    public boolean concerne(int fourchette) {
        return f1 == fourchette || f2 == fourchette;
    }
}