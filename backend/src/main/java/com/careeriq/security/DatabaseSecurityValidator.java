package com.careeriq.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;

/**
 * Validates database connection settings and credentials on startup.
 * Enforces strict non-empty and non-placeholder passwords in production profiles,
 * and warns with clear diagnostics in development if password is missing for SCRAM auth.
 */
@Component
public class DatabaseSecurityValidator {

    private static final Logger log = LoggerFactory.getLogger(DatabaseSecurityValidator.class);

    private static final List<String> INSECURE_PASSWORDS = List.of(
            "password",
            "postgres",
            "root",
            "admin",
            "changeme",
            "123456"
    );

    private final Environment env;
    private final String dbUrl;
    private final String dbUsername;
    private final String dbPassword;

    public DatabaseSecurityValidator(
            Environment env,
            @Value("${spring.datasource.url:}") String dbUrl,
            @Value("${spring.datasource.username:}") String dbUsername,
            @Value("${spring.datasource.password:}") String dbPassword
    ) {
        this.env = env;
        this.dbUrl = dbUrl;
        this.dbUsername = dbUsername;
        this.dbPassword = dbPassword;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void validateOnStartup() {
        validateConfiguration();
    }

    public void validateConfiguration() {
        boolean isProduction = isProductionEnvironment(env);

        if (isProduction) {
            if (dbPassword == null || dbPassword.trim().isEmpty()) {
                throw new IllegalStateException(
                        "Production environment strictly requires a configured database password. " +
                        "Please set DB_PASSWORD or SPRING_DATASOURCE_PASSWORD."
                );
            }

            String lowerPass = dbPassword.trim().toLowerCase(Locale.ROOT);
            for (String insecure : INSECURE_PASSWORDS) {
                if (lowerPass.equals(insecure)) {
                    throw new IllegalStateException(
                            "Configured database password uses an insecure default/placeholder ('" + insecure + "'). " +
                            "Production requires a strong, high-entropy password."
                    );
                }
            }

            if (dbUsername == null || dbUsername.trim().isEmpty()) {
                throw new IllegalStateException("Production environment strictly requires a configured database username (DB_USERNAME).");
            }

            log.info("Production database security validated. URL: {}, Username: {}",
                    sanitizeDbUrl(dbUrl), dbUsername);
        } else {
            if (dbPassword == null || dbPassword.trim().isEmpty()) {
                log.warn("Notice: Database password is not set. If local PostgreSQL uses SCRAM authentication, " +
                        "set DB_PASSWORD in your environment or Windows User Environment to prevent authentication failures.");
            }
        }
    }

    public static boolean isProductionEnvironment(Environment env) {
        if (env == null) {
            return false;
        }
        return env.matchesProfiles("prod") || env.matchesProfiles("production");
    }

    public static String sanitizeDbUrl(String url) {
        if (url == null || url.isBlank()) return "not configured";
        // Remove credentials if embedded in URL (e.g. postgresql://user:password@host/db)
        return url.replaceAll("://[^:@]+:[^@]+@", "://***:***@");
    }
}
