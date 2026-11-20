package com.example.monitor_service;

import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class HistoriqueService {

    // Ordre de Lamport : horloge, puis identifiant du philosophe pour départager les égalités.
    private static final Comparator<Evenement> ORDRE_LAMPORT =
            Comparator.comparingLong(Evenement::horloge).thenComparing(Evenement::philosophe);

    // CopyOnWriteArrayList est une liste conçue pour supporter le cas d'écritures simultanées
    private final List<Evenement> evenements = new CopyOnWriteArrayList<>();

    public void ajouter(Evenement evenement) {
        evenements.add(evenement);
    }

    public List<Evenement> historique() {
        return evenements.stream().sorted(ORDRE_LAMPORT).toList().reversed();
    }
}
