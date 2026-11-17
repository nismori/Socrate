package com.example.monitor_service;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

@RestController
@RequestMapping("/evenements")
public class MonitorController {

    private final HistoriqueService historiqueService;
    private final FluxEvenements flux;

    public MonitorController(HistoriqueService historiqueService, FluxEvenements flux) {
        this.historiqueService = historiqueService;
        this.flux = flux;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void recevoir(@RequestBody Evenement evenement) {
        historiqueService.ajouter(evenement);
        flux.diffuser(evenement);
    }

    @GetMapping
    public List<Evenement> historique() {
        return historiqueService.historique();
    }

    @GetMapping(path = "/flux", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter abonner() {
        return flux.abonner();
    }
}
