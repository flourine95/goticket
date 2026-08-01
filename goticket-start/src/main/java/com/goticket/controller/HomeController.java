package com.goticket.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class HomeController {

    @GetMapping("/")
    public Map<String, Object> home() {
        return Map.of(
            "app", "GoTicket Platform API",
            "status", "UP",
            "version", "0.0.1-SNAPSHOT",
            "endpoints", Map.of(
                "health", "/actuator/health",
                "prometheus_metrics", "/actuator/prometheus",
                "info", "/actuator/info"
            )
        );
    }
}
