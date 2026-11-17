package com.example.monitor_service;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@Component
public class FluxEvenements {

    private final List<SseEmitter> abonnes = new CopyOnWriteArrayList<>();

    public SseEmitter abonner() {
        SseEmitter emitter = new SseEmitter(0L);
        abonnes.add(emitter);
        emitter.onCompletion(() -> abonnes.remove(emitter));
        emitter.onTimeout(() -> abonnes.remove(emitter));
        emitter.onError(e -> abonnes.remove(emitter));
        return emitter;
    }

    public void diffuser(Evenement evenement) {
        for (SseEmitter emitter : abonnes) {
            try {
                emitter.send(SseEmitter.event().name("evenement").data(evenement));
            } catch (IOException | IllegalStateException e) {
                abonnes.remove(emitter);
            }
        }
    }
}
