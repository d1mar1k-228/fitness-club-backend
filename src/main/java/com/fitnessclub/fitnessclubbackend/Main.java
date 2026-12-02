package com.fitnessclub.fitnessclubbackend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class Main {
    public static void main(String[] args) {
        SpringApplication.run(Main.class, args);
        System.out.println("\n=========================================");
        System.out.println("=== Fitness Club Backend запущен! ===");
        System.out.println("=========================================");
        System.out.println("API (потребуется логин): http://localhost:8080/api/memberships");
        System.out.println("Swagger UI (документация): http://localhost:8080/swagger-ui/index.html");
        System.out.println("=========================================\n");
    }
}