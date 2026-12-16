package com.hireflow.common.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class RootHealthController {

    private final String version;
    private final String environment;

    public RootHealthController(
            @Value("${app.release.version:1.11.0}") String version,
            @Value("${app.environment:development}") String environment) {
        this.version = version;
        this.environment = environment;
    }

    @GetMapping("/")
    public ResponseEntity<Map<String, String>> root() {
        return ResponseEntity.ok(Map.of(
                "application", "Hire Flow",
                "status", "UP",
                "version", version,
                "environment", environment,
                "message", "Backend is running successfully."
        ));
    }
}
