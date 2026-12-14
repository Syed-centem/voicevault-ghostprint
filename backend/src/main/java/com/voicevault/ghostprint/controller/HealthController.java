package com.voicevault.ghostprint.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

@RestController
public class HealthController {

    @GetMapping({"/", "/api/health"})
    public Map<String, Object> health() {
        return Map.of(
                "status", "UP",
                "service", "VoiceVault / GhostPrint Acoustic Defense Engine",
                "timestamp", Instant.now().toString()
        );
    }
}
