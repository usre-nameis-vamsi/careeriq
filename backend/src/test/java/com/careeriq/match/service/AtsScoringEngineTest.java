package com.careeriq.match.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AtsScoringEngineTest {

    private final AtsScoringEngine scoringEngine = new AtsScoringEngine();

    @Test
    @DisplayName("Should calculate high ATS match for aligned resume")
    void testAtsScoringHighMatch() {
        String jd = "Looking for a Senior Java Developer with Spring Boot 3, PostgreSQL, Docker, and REST APIs experience. Needs strong architecture and scalability skills.";
        String resume = "Senior Engineer with 5+ years of experience in Java 21, Spring Boot, PostgreSQL, Docker, and REST APIs. Designed scalable architecture.";

        AtsScoringEngine.AnalysisResult result = scoringEngine.analyze(jd, resume);

        assertNotNull(result);
        assertTrue(result.overallScore() >= 80, "Expected score >= 80, got: " + result.overallScore());
        assertTrue(result.matchedSkills().contains("Java"));
        assertTrue(result.matchedSkills().contains("Spring Boot"));
        assertTrue(result.matchedSkills().contains("PostgreSQL"));
        assertFalse(result.strengths().isEmpty());
        assertFalse(result.suggestedBullets().isEmpty());
    }

    @Test
    @DisplayName("Should detect missing technical skills and gaps")
    void testAtsScoringMissingSkills() {
        String jd = "Required: Java, Spring Boot, Kafka, Kubernetes, Redis, AWS.";
        String resume = "Java developer with Spring Boot and PostgreSQL experience.";

        AtsScoringEngine.AnalysisResult result = scoringEngine.analyze(jd, resume);

        assertNotNull(result);
        assertTrue(result.missingSkills().contains("Kafka") || result.missingSkills().contains("Kubernetes"));
        assertFalse(result.recommendations().isEmpty());
    }
}
