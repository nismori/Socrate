package com.example.philosopherservice;

public record EtatJeton(boolean possede, long version, long horloge) {}