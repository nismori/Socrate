package com.example.philosopherservice;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class SuperviseurClient {
    private static final Logger log = LoggerFactory.getLogger(SuperviseurClient.class);
    private final RestClient superviseur;

    public SuperviseurClient(@Value("${supervisor.url}") String url) { this.superviseur = RestClient.create(url); }

    public boolean estLibre(int f) {   // partie 2, étape 1
        try {
            return Boolean.TRUE.equals(superviseur.get().uri("/fourchettes/" + f + "/libre").retrieve().body(Boolean.class));
        } catch (RestClientException e) { log.warn("Superviseur injoignable"); return false; }
    }
    public boolean prendre(int f)      { return appeler("/fourchettes/" + f + "/prendre"); } // étape 2
    public void liberer(int f)         { appeler("/fourchettes/" + f + "/liberer"); }
    public boolean prendrePaire(int i) { return appeler("/fourchettes/paire/" + i + "/prendre"); }
    public void libererPaire(int i)    { appeler("/fourchettes/paire/" + i + "/liberer"); }

    private boolean appeler(String chemin) {
        try {
            return Boolean.TRUE.equals(superviseur.post().uri(chemin).retrieve().body(Boolean.class));
        } catch (RestClientException e) { log.warn("Superviseur injoignable ({})", chemin); return false; }
    }
}