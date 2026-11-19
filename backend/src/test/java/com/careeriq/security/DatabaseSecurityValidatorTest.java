package com.careeriq.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseSecurityValidatorTest {

    @Test
    @DisplayName("Should pass in development profile even if password is not configured")
    void testDevelopmentPassesWithoutPassword() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("dev");

        DatabaseSecurityValidator validator = new DatabaseSecurityValidator(
                env,
                "jdbc:postgresql://localhost:5432/careeriq_db",
                "postgres",
                ""
        );

        assertDoesNotThrow(validator::validateConfiguration);
    }

    @Test
    @DisplayName("Should fail in production profile when DB password is empty or null")
    void testProductionFailsWhenPasswordEmpty() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");

        DatabaseSecurityValidator validator = new DatabaseSecurityValidator(
                env,
                "jdbc:postgresql://localhost:5432/careeriq_db",
                "careeriq_user",
                "   "
        );

        IllegalStateException ex = assertThrows(IllegalStateException.class, validator::validateConfiguration);
        assertTrue(ex.getMessage().contains("strictly requires a configured database password"), ex.getMessage());
    }

    @Test
    @DisplayName("Should fail in production profile when DB password is an insecure placeholder")
    void testProductionFailsOnInsecurePlaceholder() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("production");

        DatabaseSecurityValidator validator = new DatabaseSecurityValidator(
                env,
                "jdbc:postgresql://localhost:5432/careeriq_db",
                "careeriq_user",
                "postgres"
        );

        IllegalStateException ex = assertThrows(IllegalStateException.class, validator::validateConfiguration);
        assertTrue(ex.getMessage().contains("uses an insecure default/placeholder"), ex.getMessage());
    }

    @Test
    @DisplayName("Should fail in production profile when DB username is missing")
    void testProductionFailsWhenUsernameMissing() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");

        DatabaseSecurityValidator validator = new DatabaseSecurityValidator(
                env,
                "jdbc:postgresql://localhost:5432/careeriq_db",
                "",
                "StrongProductionPass!987"
        );

        IllegalStateException ex = assertThrows(IllegalStateException.class, validator::validateConfiguration);
        assertTrue(ex.getMessage().contains("strictly requires a configured database username"), ex.getMessage());
    }

    @Test
    @DisplayName("Should pass in production profile when strong credentials are provided")
    void testProductionPassesWithValidCredentials() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");

        DatabaseSecurityValidator validator = new DatabaseSecurityValidator(
                env,
                "jdbc:postgresql://dpg-careeriq-db:5432/careeriq_db",
                "careeriq_prod_user",
                "SuperSecureProdPass#2026_xyz!"
        );

        assertDoesNotThrow(validator::validateConfiguration);
    }

    @Test
    @DisplayName("Should sanitize database URL by masking embedded passwords")
    void testSanitizeDbUrl() {
        String raw = "postgresql://careeriq_user:mySecretPassword123@dpg-xxx.render.com:5432/careeriq_db";
        String sanitized = DatabaseSecurityValidator.sanitizeDbUrl(raw);
        assertFalse(sanitized.contains("mySecretPassword123"));
        assertTrue(sanitized.contains("***:***@"));
    }
}
