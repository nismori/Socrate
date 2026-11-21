package com.example.monitor_service;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Un échec d'un test {@code faille_*} recense une faille. */
class HistoriqueServiceFaillesTests {

    @Test
    void faille_horlogesLocales_l_historiqueAfficheDeuxPhilosophesEnTrainDeMangerAvecDeuxFourchettes() {
        HistoriqueService service = new HistoriqueService();
        // Exécution réelle valide : A fait un cycle complet et rend les fourchettes, PUIS B fait le sien.
        for (String philosophe : List.of("A", "B")) {
            service.ajouter(new Evenement(philosophe, TypeEvenement.PENSER, 1));
            service.ajouter(new Evenement(philosophe, TypeEvenement.MANGER_ATTENTE, 2));
            service.ajouter(new Evenement(philosophe, TypeEvenement.MANGER, 3));
            service.ajouter(new Evenement(philosophe, TypeEvenement.PENSER, 4));
        }

        Set<String> enTrainDeManger = new HashSet<>();
        int maxSimultanes = 0;
        for (Evenement evenement : service.historique().reversed()) {
            if (evenement.type() == TypeEvenement.MANGER) {
                enTrainDeManger.add(evenement.philosophe());
            } else {
                enTrainDeManger.remove(evenement.philosophe());
            }
            maxSimultanes = Math.max(maxSimultanes, enTrainDeManger.size());
        }

        assertEquals(1, maxSimultanes,
                "horloges non synchronisées (pas de fusion de Lamport) : l'ordre trié contredit l'exécution réelle");
    }
}
