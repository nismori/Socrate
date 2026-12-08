package com.example.supervisor_service;

import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/fourchettes")
public class SupervisorController {
    private final Fourchettes fourchettes;
    public SupervisorController(Fourchettes fourchettes) { this.fourchettes = fourchettes; }

    @GetMapping("/{f}/libre")          public boolean libre(@PathVariable int f)        { return fourchettes.estLibre(f); }
    @PostMapping("/{f}/prendre")       public boolean prendre(@PathVariable int f)      { return fourchettes.prendreUne(f); }
    @PostMapping("/{f}/liberer")       public void liberer(@PathVariable int f)         { fourchettes.liberer(f); }
    @PostMapping("/paire/{i}/prendre") public boolean prendrePaire(@PathVariable int i) { return fourchettes.prendrePaire(i); }
    @PostMapping("/paire/{i}/liberer") public void libererPaire(@PathVariable int i)    { fourchettes.libererPaire(i); }

    @GetMapping
    public Map<String, Object> etat() {
        return Map.of("verrou", fourchettes.avecVerrou(),
                "occupees", fourchettes.etat(),
                "violations", fourchettes.violations());
    }
}