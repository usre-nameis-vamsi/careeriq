package com.careeriq.security;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class JwtTokenProvider {

    private static final Logger log = LoggerFactory.getLogger(JwtTokenProvider.class);

    public static final String DEV_FALLBACK_SECRET =
            "careeriq-development-jwt-signing-key-minimum-256-bits-do-not-use-in-production!";

    private static final List<String> INSECURE_PLACEHOLDERS = List.of(
            DEV_FALLBACK_SECRET,
            "careeriqsecretkey",
            "careeriq-secret",
            "generate_a_secure",
            "your-production-jwt-secret",
            "your-secret-key",
            "placeholder",
            "changeme",
            "change-me",
            "12345678901234567890123456789012"
    );

    private final SecretKey key;
    private final long jwtExpirationInMs;

    public JwtTokenProvider(
            @Value("${app.jwt.secret:}") String secret,
            @Value("${app.jwt.expiration-ms:86400000}") long jwtExpirationInMs
    ) {
        this(secret, jwtExpirationInMs, null);
    }

    public JwtTokenProvider(
            String secret,
            long jwtExpirationInMs,
            Environment env
    ) {
        this.jwtExpirationInMs = jwtExpirationInMs;
        this.key = initializeKey(secret, env);
    }

    private SecretKey initializeKey(String secret, Environment env) {
        boolean isProduction = isProductionEnvironment(env);
        boolean isTest = isTestEnvironment(env);

        String trimmedSecret = (secret != null) ? secret.trim() : "";

        if (isProduction) {
            // Production MUST require a non-null, non-blank JWT_SECRET
            if (trimmedSecret.isEmpty()) {
                throw new IllegalStateException(
                        "JWT_SECRET environment variable is missing or empty. " +
                        "Production environment strictly requires a secure, high-entropy JWT_SECRET (at least 32 characters / 256 bits)."
                );
            }

            // Production must reject insufficiently strong secrets (< 32 characters / 256 bits)
            if (trimmedSecret.getBytes(StandardCharsets.UTF_8).length < 32) {
                throw new IllegalStateException(
                        "Configured JWT_SECRET is insufficiently strong (length: " + trimmedSecret.length() +
                        " chars). Production requires at least 32 characters (256 bits)."
                );
            }

            // Production must reject known template or placeholder secrets
            String lower = trimmedSecret.toLowerCase(Locale.ROOT);
            for (String placeholder : INSECURE_PLACEHOLDERS) {
                if (lower.contains(placeholder.toLowerCase(Locale.ROOT))) {
                    throw new IllegalStateException(
                            "Configured JWT_SECRET contains an insecure placeholder or template value ('" +
                            placeholder + "'). Production requires a unique, high-entropy secret."
                    );
                }
            }

            // Derived from secret to guarantee token consistency across multi-instance restarts.
            // Ephemeral key generation is strictly forbidden in production.
            log.info("JWT provider successfully initialized with secure production signing secret.");
            return Keys.hmacShaKeyFor(trimmedSecret.getBytes(StandardCharsets.UTF_8));
        }

        if (isTest) {
            // Tests may use an isolated ephemeral key if no secret is explicitly configured
            if (trimmedSecret.getBytes(StandardCharsets.UTF_8).length >= 32) {
                return Keys.hmacShaKeyFor(trimmedSecret.getBytes(StandardCharsets.UTF_8));
            }
            log.info("JWT provider initialized with isolated ephemeral key for test profile.");
            return Jwts.SIG.HS256.key().build();
        }

        // Local development:
        if (trimmedSecret.getBytes(StandardCharsets.UTF_8).length >= 32) {
            log.info("JWT provider initialized with configured development JWT secret.");
            return Keys.hmacShaKeyFor(trimmedSecret.getBytes(StandardCharsets.UTF_8));
        }

        // Local development fallback: explicitly configured dev secret for session persistence across restarts
        log.warn("SECURITY NOTICE: JWT_SECRET environment variable is not configured. " +
                 "Using explicitly configured development secret for local session persistence. " +
                 "DO NOT USE IN PRODUCTION.");
        return Keys.hmacShaKeyFor(DEV_FALLBACK_SECRET.getBytes(StandardCharsets.UTF_8));
    }

    public static boolean isProductionEnvironment(Environment env) {
        if (env != null) {
            return env.matchesProfiles("prod", "production");
        }
        String profiles = System.getProperty("spring.profiles.active", System.getenv("SPRING_PROFILES_ACTIVE"));
        if (profiles != null) {
            for (String p : profiles.split(",")) {
                String trimmed = p.trim().toLowerCase(Locale.ROOT);
                if (trimmed.equals("prod") || trimmed.equals("production")) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean isTestEnvironment(Environment env) {
        if (env != null) {
            return env.matchesProfiles("test");
        }
        String profiles = System.getProperty("spring.profiles.active", System.getenv("SPRING_PROFILES_ACTIVE"));
        if (profiles != null) {
            for (String p : profiles.split(",")) {
                String trimmed = p.trim().toLowerCase(Locale.ROOT);
                if (trimmed.equals("test")) {
                    return true;
                }
            }
        }
        return false;
    }

    public String generateToken(UserPrincipal userPrincipal) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + jwtExpirationInMs);

        return Jwts.builder()
            .subject(Long.toString(userPrincipal.getId()))
            .claim("email", userPrincipal.getUsername())
            .claim("fullName", userPrincipal.getFullName())
            .issuedAt(now)
            .expiration(expiryDate)
            .signWith(key)
            .compact();
    }

    public Long getUserIdFromJWT(String token) {
        Claims claims = Jwts.parser()
            .verifyWith(key)
            .build()
            .parseSignedClaims(token)
            .getPayload();

        return Long.parseLong(claims.getSubject());
    }

    public boolean validateToken(String authToken) {
        try {
            Jwts.parser().verifyWith(key).build().parseSignedClaims(authToken);
            return true;
        } catch (JwtException | IllegalArgumentException ex) {
            log.warn("Invalid JWT token: {}", ex.getMessage());
        }
        return false;
    }
}
