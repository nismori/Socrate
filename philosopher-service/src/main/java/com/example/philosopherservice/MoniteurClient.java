package com.example.philosopherservice;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class MoniteurClient {

    private static final Logger log = LoggerFactory.getLogger(MoniteurClient.class);

    private final RestClient monitor;
    private final HorlogeLogique horloge;
    private final String nomPhilosophe;
    private final RestClient supervisor;

    public MoniteurClient(HorlogeLogique horloge,
                          @Value("${monitor.url}") String monitorUrl,
                          @Value("${philosophe.nom}") String nomPhilosophe,  @Value ("${supervisor.url}") String supervisorUrl) {
        this.monitor = RestClient.create(monitorUrl);
        this.supervisor = RestClient.create(supervisorUrl);
        this.horloge = horloge;
        this.nomPhilosophe = nomPhilosophe;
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
            return Boolean.TRUE.equals(supervisor.get().uri("/take-fork").retrieve().body(Boolean.class));
        } catch (RestClientException e) {
            log.warn("Superviseur injoignable (take-fork)", e);
            return false;
        }
    }

    public void rendreFourchettes(int nb) {
        try {
            supervisor.post().uri("/return-fork").body(nb).retrieve().toBodilessEntity();
        } catch (RestClientException e) {
            log.warn("Superviseur injoignable (return-fork)", e);
        }
    }
}
