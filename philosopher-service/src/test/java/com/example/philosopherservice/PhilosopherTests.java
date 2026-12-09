package com.example.philosopherservice;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.RestClientException;


@ExtendWith(MockitoExtension.class)
class PhilosopherTests {

    @Mock
    private PairsClient pairs;

    private HorlogeLogique horloge;
    private ProtocoleJetons protocoleJetons;

    @BeforeEach
    void setUp() {
        when(pairs.nombre()).thenReturn(3);
        horloge = new HorlogeLogique();
        protocoleJetons = new ProtocoleJetons(0, 50, horloge, pairs);
        protocoleJetons.initialiser(); // protocoleJetons possède une première fourchette associée à son id (0)
    }

    @Test
    void testReceptionDemandeMetAJourHorloge() {
        // l'horloge s'incrémente bien de 1 quand on demande une fourchette
        protocoleJetons.recevoirDemande(new Demande(1, 1, 42, 1, 2));
        assertEquals(43, horloge.valeur());
    }

    @Test
    void testJetonDonneALaDemandeLaPlusPrioritaire() {
        protocoleJetons.demander(0, 1);
        protocoleJetons.recevoirDemande(new Demande(1, 1, 10, 0, 2)); // Philosophe 1, horloge 10
        protocoleJetons.recevoirDemande(new Demande(2, 1, 5, 0, 2)); // Philosophe 2, horloge 5
        protocoleJetons.liberer();

        // envois faits en arrière-plan : timeout attend l'appel (1 s max), after attend avant de vérifier
        verify(pairs, timeout(1000)).envoyerJeton(eq(2), argThat(jeton -> jeton.fourchette() == 0));
        verify(pairs, after(100).never()).envoyerJeton(eq(1), any());
    }

    @Test
    void testJetonEnDoublonIgnore() {
        Jeton f1 = new Jeton(1, 1, 1, 1);
        //Jeton f2 = new Jeton(1, 3, 1, 1); créé une erreur
        protocoleJetons.recevoirJeton(f1);
        protocoleJetons.recevoirDemande(new Demande(2, 1, 10, 1, 2));
        protocoleJetons.recevoirJeton(f1); // Philosophe 0 ne peut pas accepter f1 car il n'a pas la bonne version (3)

        assertFalse(protocoleJetons.etatJeton(1).possede());
        verify(pairs, after(200).times(1)).envoyerJeton(eq(2), argThat(jeton -> jeton.fourchette() == 1)); // Jeton 1 n'a jamais été accepté
    }

    @Test
    void testChoisirFourchettes() {
        int[] fourchettes = protocoleJetons.choisirFourchettes();

        assertAll( // Vérifie qu'on a bien deux fourchettes distinctes, triées et existantes
                () -> assertEquals(2, fourchettes.length),
                () -> assertTrue(fourchettes[0] < fourchettes[1]),
                () -> assertTrue(fourchettes[0] >= 0 && fourchettes[1] < 3));
    }

    @Test
    void testLibererTransmetLesJetons() throws InterruptedException {
        protocoleJetons.recevoirJeton(new Jeton(1, 1, 1, 1));
        protocoleJetons.demander(0, 1);
        protocoleJetons.attendreFourchettes();
        protocoleJetons.recevoirDemande(new Demande(1, 1, 0, 0, 1));
        verify(pairs, after(100).never()).envoyerJeton(anyInt(), any()); // Pas d'envoi ; Philosophe 0 mange
        protocoleJetons.liberer();

        verify(pairs, timeout(1000)).diffuserLiberation(argThat(demande -> demande.id() == 0));
        verify(pairs, timeout(1000)).envoyerJeton(eq(1), argThat(jeton -> jeton.fourchette() == 0));
        verify(pairs, timeout(1000)).envoyerJeton(eq(1), argThat(jeton -> jeton.fourchette() == 1));
    }

    @Test
    void testEchecEnvoiJetonRetransmis() throws InterruptedException {
        doThrow(new RestClientException("P1 injoignable"))
                .doNothing()
                .when(pairs).envoyerJeton(anyInt(), any());
        protocoleJetons.recevoirDemande(new Demande(1, 1, 5, 0, 1));
        verify(pairs, timeout(1000)).envoyerJeton(eq(1), any()); // attend le 1er envoi (en échec), fait en arrière-plan
        Thread.sleep(100); // laisse le temps au jeton d'être mis en file d'attente
        protocoleJetons.retransmettreJetons();

        ArgumentCaptor<Jeton> envois = ArgumentCaptor.forClass(Jeton.class); // Contiendra les deux envois (échec et réussite)
        verify(pairs, timeout(1000).times(2)).envoyerJeton(eq(1), envois.capture()); // envois.capture() <=> any(). Peu importe ce qui a été envoyé, il est enregistré dans la variable envois
        assertEquals(envois.getAllValues().get(0), envois.getAllValues().get(1));
    }
}
