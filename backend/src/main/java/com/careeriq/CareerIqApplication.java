package com.careeriq;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

@SpringBootApplication
public class CareerIqApplication {

    private static final Logger log = LoggerFactory.getLogger(CareerIqApplication.class);

    public static void main(String[] args) {
        initEnvironment();
        SpringApplication.run(CareerIqApplication.class, args);
    }

    private static void initEnvironment() {
        if (isProductionEnvironment()) {
            log.info("Production profile detected (SPRING_PROFILES_ACTIVE contains 'prod'/'production'); skipping local .env and Windows User Environment fallback.");
            return;
        }

        // 1. Try loading from .env files in common locations
        loadDotEnvFile();

        // 2. On Windows, check HKCU\Environment registry
        loadWindowsUserEnvironmentFallback();
    }

    public static boolean isProductionEnvironment() {
        String profiles = System.getenv("SPRING_PROFILES_ACTIVE");
        if (profiles == null || profiles.isBlank()) {
            profiles = System.getProperty("spring.profiles.active");
        }
        if (profiles != null && !profiles.isBlank()) {
            for (String p : profiles.split(",")) {
                String trimmed = p.trim().toLowerCase();
                if ("prod".equals(trimmed) || "production".equals(trimmed)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void loadDotEnvFile() {
        if (isProductionEnvironment()) {
            return;
        }
        List<String> candidates = List.of(
                ".env",
                "../.env",
                "backend/.env"
        );

        for (String path : candidates) {
            File f = new File(path);
            if (f.exists() && f.isFile()) {
                try (BufferedReader reader = new BufferedReader(new FileReader(f, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        line = line.trim();
                        if (line.isEmpty() || line.startsWith("#")) continue;
                        int eqIdx = line.indexOf('=');
                        if (eqIdx > 0) {
                            String key = line.substring(0, eqIdx).trim();
                            String value = line.substring(eqIdx + 1).trim();
                            if ((value.startsWith("\"") && value.endsWith("\"")) ||
                                (value.startsWith("'") && value.endsWith("'"))) {
                                value = value.substring(1, value.length() - 1);
                            }
                            if (System.getProperty(key) == null && System.getenv(key) == null && !value.isEmpty()) {
                                System.setProperty(key, value);
                            }
                        }
                    }
                    log.info("Loaded configuration properties from {}", f.getAbsolutePath());
                    break;
                } catch (Exception e) {
                    log.warn("Could not read .env file at {}: {}", path, e.getMessage());
                }
            }
        }
    }

    private static void loadWindowsUserEnvironmentFallback() {
        if (isProductionEnvironment()) {
            return;
        }
        if (!System.getProperty("os.name", "").toLowerCase().contains("win")) {
            return;
        }

        List<String> envKeys = List.of(
                "DB_PASSWORD",
                "DB_USERNAME",
                "DB_HOST",
                "DB_PORT",
                "DB_NAME",
                "DB_URL",
                "JWT_SECRET",
                "GEMINI_API_KEY",
                "ADZUNA_APP_ID",
                "ADZUNA_APP_KEY",
                "ADZUNA_COUNTRY",
                "ADZUNA_ENABLED",
                "R2_ACCOUNT_ID",
                "R2_ACCESS_KEY_ID",
                "R2_SECRET_ACCESS_KEY",
                "R2_BUCKET_NAME",
                "R2_ENDPOINT",
                "B2_ENDPOINT",
                "B2_REGION",
                "B2_BUCKET",
                "B2_KEY_ID",
                "B2_APPLICATION_KEY"
        );
        for (String key : envKeys) {
            if (System.getProperty(key) == null && System.getenv(key) == null) {
                String val = queryWindowsRegistry(key);
                if (val != null && !val.isBlank()) {
                    System.setProperty(key, val);
                    log.info("Discovered and mapped {} from Windows User Environment", key);
                }
            }
        }
    }

    private static String queryWindowsRegistry(String key) {
        try {
            Process process = new ProcessBuilder("reg", "query", "HKCU\\Environment", "/v", key)
                    .redirectErrorStream(true)
                    .start();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.contains(key) && line.contains("REG_SZ")) {
                        String[] parts = line.trim().split("\\s+");
                        if (parts.length >= 3) {
                            return parts[2].trim();
                        }
                    }
                }
            }
            process.waitFor();
        } catch (Exception ignored) {}
        return null;
    }
}
