package com.example.philosopherservice;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

// Messages reçus des autres philosophes
@RestController
@RequestMapping("/protocole")
public class ProtocoleController {

    private final ProtocoleJetons protocole;

    public ProtocoleController(ProtocoleJetons protocole) {
        this.protocole = protocole;
    }

    @PostMapping("/demande")
    public void demande(@RequestBody Demande demande) {
        protocole.recevoirDemande(demande);
    }

    // [P5]
    @PostMapping("/liberation")
    public void liberation(@RequestBody Demande demande) {
        protocole.recevoirLiberation(demande);
    }

    @PostMapping("/jeton")
    public void jeton(@RequestBody Jeton jeton) {
        protocole.recevoirJeton(jeton);
    }

    @GetMapping("/jeton/{fourchette}")
    public EtatJeton etatJeton(@PathVariable int fourchette) {
        return protocole.etatJeton(fourchette);
    }
}