package com.example.philosopherservice;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.client.RestClient;

import java.util.concurrent.ThreadLocalRandom;

@Controller
public class PhilosopherController {
    private static final int DELAI_MIN_SECONDES = 5;
    private static final int DELAI_MAX_SECONDES = 10;

    private final MoniteurClient moniteur;

    private int nb_forks = 0;

    public PhilosopherController(MoniteurClient moniteur) {
        this.moniteur = moniteur;
    }

    @GetMapping("/")
    public String redirect() {
        return "redirect:/penser";
    }

    @GetMapping("/penser")
    public String penser(Model model) {
        moniteur.signaler(TypeEvenement.PENSER);
        int delai = ThreadLocalRandom.current().nextInt(DELAI_MIN_SECONDES, DELAI_MAX_SECONDES);
        model.addAttribute("delai", delai);
        return "penser";
    }


    @GetMapping("/manger_attente")
    public String mangerAttente(Model model) {
        int time = 1;
        while (nb_forks < 2) {
            System.out.println(time);
            Boolean gotFork = moniteur.getSupervisor().get().uri("/take-fork").retrieve().body(Boolean.class);
            if (Boolean.TRUE.equals(gotFork)) {
                nb_forks++;
            } else {
                time++;
            }
        }
        moniteur.signaler(TypeEvenement.MANGER_ATTENTE);
        model.addAttribute("delai", time);
        return "manger_attente";
    }


    @GetMapping("/manger")
    public String manger(Model model) {
        moniteur.signaler(TypeEvenement.MANGER);
        int delai = ThreadLocalRandom.current().nextInt(DELAI_MIN_SECONDES, DELAI_MAX_SECONDES);
        model.addAttribute("delai", delai);
        this.moniteur.getSupervisor().post().uri("/return-fork").body(2);
        this.nb_forks = 0;
        return "manger";
    }


}
