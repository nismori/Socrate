package com.example.monitor_service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HistoriqueServiceTests {

    @Test
    void historiqueTrieParHorlogePuisParPhilosophe() {
        HistoriqueService service = new HistoriqueService();
        service.ajouter(new Evenement("platon", TypeEvenement.MANGER, 3));
        service.ajouter(new Evenement("socrate", TypeEvenement.PENSER, 1));
        service.ajouter(new Evenement("aristote", TypeEvenement.MANGER_ATTENTE, 3));

        List<Evenement> historique = service.historique();

        assertEquals(List.of("socrate", "aristote", "platon"),
                historique.stream().map(Evenement::philosophe).toList());
    }
}
