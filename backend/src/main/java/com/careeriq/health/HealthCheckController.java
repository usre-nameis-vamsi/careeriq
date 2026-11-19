package com.careeriq.health;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@CrossOrigin(origins = "*")
public class HealthCheckController {

    @Value("${spring.application.name:careeriq-backend}")
    private String applicationName;

    @GetMapping({"/api/health", "/health"})
    public ResponseEntity<HealthCheckResponse> getHealth() {
        HealthCheckResponse response = new HealthCheckResponse(
                "UP",
                applicationName,
                "1.0.0",
                Instant.now(),
                "running"
        );
        return ResponseEntity.ok(response);
    }
}
