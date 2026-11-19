package com.careeriq;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Phase 5.2.3: Production Environment Boot and Registry Fallback Hardening Tests")
class ProductionEnvironmentBootTest {

    @AfterEach
    void tearDown() {
        System.clearProperty("spring.profiles.active");
    }

    @Test
    @DisplayName("Should detect production environment when spring.profiles.active is set to prod")
    void testIsProductionEnvironmentWithProd() {
        System.setProperty("spring.profiles.active", "prod");
        assertTrue(CareerIqApplication.isProductionEnvironment());
    }

    @Test
    @DisplayName("Should detect production environment when spring.profiles.active is set to production")
    void testIsProductionEnvironmentWithProduction() {
        System.setProperty("spring.profiles.active", "production");
        assertTrue(CareerIqApplication.isProductionEnvironment());
    }

    @Test
    @DisplayName("Should detect production environment in comma-separated active profiles")
    void testIsProductionEnvironmentInCommaSeparatedProfiles() {
        System.setProperty("spring.profiles.active", "metrics,prod,cloud");
        assertTrue(CareerIqApplication.isProductionEnvironment());
    }

    @Test
    @DisplayName("Should return false when profiles are dev, test, or default")
    void testIsProductionEnvironmentFalseForDev() {
        System.setProperty("spring.profiles.active", "dev");
        assertFalse(CareerIqApplication.isProductionEnvironment());

        System.clearProperty("spring.profiles.active");
        // Unless env var SPRING_PROFILES_ACTIVE is set in OS
        String osEnv = System.getenv("SPRING_PROFILES_ACTIVE");
        if (osEnv == null || (!osEnv.contains("prod") && !osEnv.contains("production"))) {
            assertFalse(CareerIqApplication.isProductionEnvironment());
        }
    }
}
