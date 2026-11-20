package com.example.philosopherservice;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

@Controller
public class PhilosopherController {
    private final CyclePhilosophe cycle;

    public PhilosopherController(CyclePhilosophe cycle) {
        this.cycle = cycle;
    }

    @GetMapping("/")
    public String index() {
        return "philosophe";
    }

    @GetMapping("/etat")
    @ResponseBody
    public EtatDto etat() {
        return cycle.etat();
    }
}
