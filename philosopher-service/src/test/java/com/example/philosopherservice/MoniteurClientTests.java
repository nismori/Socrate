package com.example.philosopherservice;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

/** Un échec d'un test {@code faille_*} recense une faille. */
class MoniteurClientTests {

    private final MoniteurClient client =
            new MoniteurClient(new HorlogeLogique(), "http://localhost:1", "test", "http://localhost:1", "jetons", 0);

    @Test
    void faille_retourDeFourchettesPerduSilencieusement() {
        assertThrows(Exception.class, () -> client.rendreFourchettes(),
                "superviseur injoignable : l'échec est avalé, l'appelant croit avoir rendu ses fourchettes alors qu'elles sont perdues");
    }
}
