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

    private final RestClient restClient;
    private final HorlogeLogique horloge;
    private final String nomPhilosophe;

    public MoniteurClient(HorlogeLogique horloge,
                          @Value("${monitor.url}") String monitorUrl,
                          @Value("${philosophe.nom}") String nomPhilosophe) {
        this.restClient = RestClient.create(monitorUrl);
        this.horloge = horloge;
        this.nomPhilosophe = nomPhilosophe;
    }

    public void signaler(TypeEvenement type) {
        Evenement evenement = new Evenement(nomPhilosophe, type, horloge.tick());
        try {
            restClient.post().uri("/evenements").body(evenement).retrieve().toBodilessEntity();
        } catch (RestClientException e) {
            log.warn("Moniteur injoignable, événement perdu : {}", evenement, e);
        }
    }
}
