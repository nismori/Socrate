package com.example.monitor_service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HistoriqueServiceTests {

    @Test
    void historiqueTrieParHorlogePuisParPhilosophe() {
        HistoriqueService service = new HistoriqueService();
        service.ajouter(new Evenement("platon", TypeEvenement.EATING, 3));
        service.ajouter(new Evenement("socrate", TypeEvenement.DONE, 1));
        service.ajouter(new Evenement("aristote", TypeEvenement.HUNGRY, 3));

        List<Evenement> historique = service.historique();

        assertEquals(List.of("platon", "aristote", "socrate"), // le plus récent en premier
                historique.stream().map(Evenement::philosophe).toList());
    }
}
