package com.careeriq.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Phase 5.2.2: CORS Production Security & Origin Hardening Tests")
class CorsProductionSecurityTest {

    @Test
    @DisplayName("Production startup fails when CORS allowed-origins contains wildcard (*)")
    void testProductionRejectsWildcardOrigin() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");

        SecurityConfig config = new SecurityConfig();
        ReflectionTestUtils.setField(config, "environment", env);
        ReflectionTestUtils.setField(config, "allowedOrigins", "*");

        IllegalStateException ex = assertThrows(IllegalStateException.class, config::corsConfigurationSource);
        assertTrue(ex.getMessage().contains("strictly forbids wildcard or localhost CORS allowed-origins"), ex.getMessage());
    }

    @Test
    @DisplayName("Production startup fails when CORS allowed-origins contains localhost")
    void testProductionRejectsLocalhostOrigin() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("production");

        SecurityConfig config = new SecurityConfig();
        ReflectionTestUtils.setField(config, "environment", env);
        ReflectionTestUtils.setField(config, "allowedOrigins", "http://localhost:4200");

        IllegalStateException ex = assertThrows(IllegalStateException.class, config::corsConfigurationSource);
        assertTrue(ex.getMessage().contains("strictly forbids wildcard or localhost CORS allowed-origins"), ex.getMessage());
    }

    @Test
    @DisplayName("Production startup succeeds when explicit HTTPS frontend origin is configured")
    void testProductionAcceptsExplicitHttpsOrigin() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");

        SecurityConfig config = new SecurityConfig();
        ReflectionTestUtils.setField(config, "environment", env);
        ReflectionTestUtils.setField(config, "allowedOrigins", "https://careeriq-frontend.onrender.com");

        UrlBasedCorsConfigurationSource source = (UrlBasedCorsConfigurationSource) config.corsConfigurationSource();
        CorsConfiguration cors = source.getCorsConfigurations().get("/**");

        assertNotNull(cors);
        assertEquals(1, cors.getAllowedOrigins().size());
        assertEquals("https://careeriq-frontend.onrender.com", cors.getAllowedOrigins().get(0));
        assertTrue(cors.getAllowCredentials());
    }

    @Test
    @DisplayName("Development profile permits localhost origin patterns")
    void testDevelopmentAcceptsLocalhostPatterns() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("dev");

        SecurityConfig config = new SecurityConfig();
        ReflectionTestUtils.setField(config, "environment", env);
        ReflectionTestUtils.setField(config, "allowedOrigins", "http://localhost:4200,http://localhost:*");

        UrlBasedCorsConfigurationSource source = (UrlBasedCorsConfigurationSource) config.corsConfigurationSource();
        CorsConfiguration cors = source.getCorsConfigurations().get("/**");

        assertNotNull(cors);
        assertNotNull(cors.getAllowedOriginPatterns());
        assertTrue(cors.getAllowedOriginPatterns().contains("http://localhost:4200"));
    }
}
