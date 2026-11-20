package com.example.supervisor_service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@SpringBootApplication
public class SupervisorServiceApplication {


    public static void main(String[] args) {
        SpringApplication.run(SupervisorServiceApplication.class, args);
    }


}
