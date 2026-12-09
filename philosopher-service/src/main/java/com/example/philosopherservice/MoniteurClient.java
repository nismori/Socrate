package com.example.philosopherservice;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;

@Component
public class MoniteurClient {

    private static final Logger log = LoggerFactory.getLogger(MoniteurClient.class);

    private final RestClient monitor;
    private final HorlogeLogique horloge;
    private final String nomPhilosophe;
    private final RestClient supervisor;
    private final int id;
    private List<Integer> forks = List.of();


    public MoniteurClient(HorlogeLogique horloge,
                          @Value("${monitor.url}") String monitorUrl,
                          @Value("${philosophe.nom}") String nomPhilosophe, @Value("${supervisor.url}") String supervisorUrl, @Value("${philosophe.mode}") String mode, @Value("${philosophe.id}") int id) {
        this.monitor = RestClient.create(monitorUrl);
        this.supervisor = RestClient.create(supervisorUrl);
        this.horloge = horloge;
        this.nomPhilosophe = nomPhilosophe;
        int temp_id = id;
        if ("paire".equals(mode)) {
            try {
                temp_id = supervisor.post().uri("/register").retrieve().body(Integer.class);
            } catch (RestClientException e) {
                log.error("Erreur lors de l'enregistrement du philosophe", e);
                throw new RuntimeException("Erreur lors de l'enregistrement du philosophe", e);
            }
        }
        this.id= temp_id;

    }

    public void signaler(TypeEvenement type) {
        Evenement evenement = new Evenement(nomPhilosophe, type, horloge.tick());
        try {
            monitor.post().uri("/evenements").body(evenement).retrieve().toBodilessEntity();
        } catch (RestClientException e) {
            log.warn("Moniteur injoignable, événement perdu : {}", evenement, e);
        }
    }

    public boolean prendreFourchette() {
        try {
            System.out.println("Philosopher " + id + " is trying to take forks...");

            forks = supervisor.post()
                    .uri(uriBuilder -> uriBuilder
                            .path("/take-forks")
                            .queryParam("philosopher_id", id)
                            .build())
                    .retrieve()
                    .body(new ParameterizedTypeReference<List<Integer>>() {});

            return !forks.isEmpty();

        } catch (RestClientException e) {
            log.warn("Superviseur injoignable (take-forks)", e);
            forks = List.of();
            return false;
        }
    }

    public void rendreFourchettes() {
        try {
            System.out.println("Philosopher " + id + " is returning forks...");
            supervisor.post()
                    .uri(uriBuilder -> uriBuilder
                            .path("/return-forks")
                            .queryParam("list_of_forks", forks)
                            .build())
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            log.warn("Superviseur injoignable (return-fork)", e);
        }
    }
}
