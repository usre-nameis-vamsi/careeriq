package com.careeriq.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Phase 5.0.1: JWT Production Security & Secret Enforcement Tests")
class JwtProductionSecurityTest {

    private static final String STRONG_VALID_SECRET =
            "c8f92a10b47e43598d1a6c4290123ef51234567890abcdef1234567890abcdef";

    private UserPrincipal createMockPrincipal(Long id, String email) {
        return new UserPrincipal(id, email, "+1234567890", "encodedPass", "Test User", Collections.emptyList());
    }

    @Test
    @DisplayName("Production startup fails with IllegalStateException when JWT_SECRET is null")
    void testProductionFailsWhenSecretIsNull() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                new JwtTokenProvider(null, 86400000L, env)
        );
        assertTrue(ex.getMessage().contains("JWT_SECRET environment variable is missing or empty"),
                "Expected failure message regarding missing JWT_SECRET, got: " + ex.getMessage());
    }

    @Test
    @DisplayName("Production startup fails with IllegalStateException when JWT_SECRET is empty or whitespace")
    void testProductionFailsWhenSecretIsEmptyOrWhitespace() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("production");

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                new JwtTokenProvider("   ", 86400000L, env)
        );
        assertTrue(ex.getMessage().contains("JWT_SECRET environment variable is missing or empty"),
                "Expected failure message regarding missing JWT_SECRET, got: " + ex.getMessage());
    }

    @Test
    @DisplayName("Production startup fails when JWT_SECRET is shorter than 32 characters (256 bits)")
    void testProductionFailsWhenSecretIsTooShort() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");

        String shortSecret = "short-secret-under-32-chars"; // 27 chars
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                new JwtTokenProvider(shortSecret, 86400000L, env)
        );
        assertTrue(ex.getMessage().contains("insufficiently strong"),
                "Expected failure message regarding insufficient secret length, got: " + ex.getMessage());
    }

    @Test
    @DisplayName("Production startup fails when JWT_SECRET is a known template or placeholder")
    void testProductionFailsWhenSecretIsKnownPlaceholder() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");

        String placeholderSecret = "your-production-jwt-secret-placeholder-minimum-32-chars";
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                new JwtTokenProvider(placeholderSecret, 86400000L, env)
        );
        assertTrue(ex.getMessage().contains("insecure placeholder or template"),
                "Expected failure message regarding placeholder secret, got: " + ex.getMessage());
    }

    @Test
    @DisplayName("Production startup fails when JWT_SECRET is the development fallback key")
    void testProductionFailsWhenUsingDevFallbackInProd() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                new JwtTokenProvider(JwtTokenProvider.DEV_FALLBACK_SECRET, 86400000L, env)
        );
        assertTrue(ex.getMessage().contains("insecure placeholder or template"),
                "Expected failure message regarding development fallback in production, got: " + ex.getMessage());
    }

    @Test
    @DisplayName("Production succeeds with strong high-entropy secret and validates tokens properly")
    void testProductionSucceedsWithStrongSecret() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");

        JwtTokenProvider provider = new JwtTokenProvider(STRONG_VALID_SECRET, 86400000L, env);
        assertNotNull(provider);

        UserPrincipal principal = createMockPrincipal(42L, "prod.user@careeriq.internal");
        String token = provider.generateToken(principal);

        assertNotNull(token);
        assertTrue(provider.validateToken(token));
        assertEquals(42L, provider.getUserIdFromJWT(token));
    }

    @Test
    @DisplayName("Multi-instance token consistency: instances sharing the same production secret can validate interchangeably")
    void testProductionMultiInstanceConsistency() {
        MockEnvironment env1 = new MockEnvironment();
        env1.setActiveProfiles("prod");

        MockEnvironment env2 = new MockEnvironment();
        env2.setActiveProfiles("prod");

        JwtTokenProvider instance1 = new JwtTokenProvider(STRONG_VALID_SECRET, 86400000L, env1);
        JwtTokenProvider instance2 = new JwtTokenProvider(STRONG_VALID_SECRET, 86400000L, env2);

        UserPrincipal principal = createMockPrincipal(99L, "multi.instance@careeriq.internal");
        String tokenFromInstance1 = instance1.generateToken(principal);

        assertTrue(instance2.validateToken(tokenFromInstance1), "Instance 2 must validate token generated by Instance 1");
        assertEquals(99L, instance2.getUserIdFromJWT(tokenFromInstance1));
    }

    @Test
    @DisplayName("Test profile initializes an isolated ephemeral key when secret is unset")
    void testTestProfileInitializesEphemeralKey() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("test");

        JwtTokenProvider testProvider = new JwtTokenProvider("", 86400000L, env);
        assertNotNull(testProvider);

        UserPrincipal principal = createMockPrincipal(101L, "test.user@careeriq.test");
        String token = testProvider.generateToken(principal);

        assertNotNull(token);
        assertTrue(testProvider.validateToken(token));
        assertEquals(101L, testProvider.getUserIdFromJWT(token));
    }

    @Test
    @DisplayName("Development profile uses deterministic dev fallback secret across restarts when unset")
    void testDevProfileUsesDeterministicDevSecret() {
        MockEnvironment env1 = new MockEnvironment();
        env1.setActiveProfiles("dev");

        MockEnvironment env2 = new MockEnvironment();
        env2.setActiveProfiles("dev");

        JwtTokenProvider restart1 = new JwtTokenProvider("", 86400000L, env1);
        JwtTokenProvider restart2 = new JwtTokenProvider(null, 86400000L, env2);

        UserPrincipal principal = createMockPrincipal(202L, "dev.user@careeriq.local");
        String tokenFromRestart1 = restart1.generateToken(principal);

        assertTrue(restart2.validateToken(tokenFromRestart1), "Restart 2 must validate token generated by Restart 1 in dev profile");
        assertEquals(202L, restart2.getUserIdFromJWT(tokenFromRestart1));
    }
}
