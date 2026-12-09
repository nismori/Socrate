package com.example.philosopherservice;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.scheduling.annotation.Scheduled;
import java.util.concurrent.CopyOnWriteArrayList;

// Envoi des messages HTTP aux autres philosophes
@Component
public class PairsClient {

    private static final Logger log = LoggerFactory.getLogger(PairsClient.class);

    private final int id;
    private final List<RestClient> pairs = new CopyOnWriteArrayList<>();
    private final SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();

    public PairsClient(@Value("${philosophe.id}") int id,
                       @Value("${philosophe.pairs:}") List<String> urls,
                       @Value("${philosophe.timeout-ms:2000}") long timeoutMs) {
        this.id = id;

        // timeout : un pair en panne ne bloque pas
        factory.setConnectTimeout(Duration.ofMillis(timeoutMs));
        factory.setReadTimeout(Duration.ofMillis(timeoutMs));

        for (String url : urls) {
            if (url.isBlank()) continue;
            pairs.add(RestClient.builder().baseUrl(url.trim()).requestFactory(factory).build());
        }
        while (pairs.size() <= id) { pairs.add(client(pairs.size())); }
    }

    // N (moi compris)
    public int nombre() {
        return pairs.size();
    }

    public void diffuserDemande(Demande demande) {
        diffuser("/protocole/demande", demande);
    }

    public void diffuserLiberation(Demande demande) {
        diffuser("/protocole/liberation", demande);
    }

    // exception si échec -> l'appelant réessaie
    public void envoyerJeton(int destinataire, Jeton jeton) {
        pairs.get(destinataire)
                .post()
                .uri("/protocole/jeton")
                .body(jeton)
                .retrieve()
                .toBodilessEntity();
    }

    // à tous sauf moi
    private void diffuser(String chemin, Demande demande) {
        for (int i = 0; i < pairs.size(); i++) {
            if (i == id) {
                continue;
            }
            try {
                pairs.get(i).post().uri(chemin).body(demande).retrieve().toBodilessEntity();
            } catch (RestClientException e) {
                log.warn("P{} injoignable ({})", i, chemin);
            }
        }
    }
    public Optional<EtatJeton> interrogerJeton(int pair, int fourchette) {
        try {
            return Optional.ofNullable(pairs.get(pair).get()
                    .uri("/protocole/jeton/{f}", fourchette).retrieve().body(EtatJeton.class));
        } catch (RestClientException e) {
            return Optional.empty();
        }
    }
    private RestClient client(int i) {
        return RestClient.builder().baseUrl("http://localhost:" + (8082 + i)).requestFactory(factory).build();
    }

    @Scheduled(fixedDelay = 2000)
    public void chercherNouveaux() {
        while (true) {
            try {
                client(pairs.size()).get().uri("/etat").retrieve().toBodilessEntity();
                log.info("Nouveau philosophe P{} ajouté", pairs.size());
                pairs.add(client(pairs.size()));
            } catch (RestClientException e) {
                return;
            }
        }
    }
}