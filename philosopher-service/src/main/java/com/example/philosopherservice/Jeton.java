package com.example.philosopherservice;

// Jeton = droit exclusif sur une fourchette
// version : +1 à chaque transfert -> doublons ignorés
public record Jeton(int fourchette, long version, int expediteur, long horloge) {
}