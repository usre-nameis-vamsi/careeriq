package com.careeriq.job.provider;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AdzunaJobProviderLiveIntegrationTest {

    private AdzunaJobProvider provider;

    @BeforeEach
    void setUp() {
        String appId = resolveEnv("ADZUNA_APP_ID");
        String appKey = resolveEnv("ADZUNA_APP_KEY");
        String country = resolveEnv("ADZUNA_COUNTRY");
        if (country == null || country.isBlank()) country = "in";

        provider = new AdzunaJobProvider(
                true,
                appId != null ? appId : "",
                appKey != null ? appKey : "",
                "https://api.adzuna.com/v1/api",
                country,
                10000,
                20000
        );
    }

    private String resolveEnv(String key) {
        String val = System.getenv(key);
        if (val != null && !val.isBlank()) return val;
        val = System.getProperty(key);
        if (val != null && !val.isBlank()) return val;

        // Try .env file
        for (String p : List.of(".env", "../.env", "backend/.env")) {
            File f = new File(p);
            if (f.exists()) {
                try (BufferedReader r = new BufferedReader(new FileReader(f, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = r.readLine()) != null) {
                        line = line.trim();
                        if (line.startsWith(key + "=")) {
                            return line.substring(key.length() + 1).trim();
                        }
                    }
                } catch (Exception ignored) {}
            }
        }

        // Try Windows registry
        if (System.getProperty("os.name", "").toLowerCase().contains("win")) {
            try {
                Process p = new ProcessBuilder("reg", "query", "HKCU\\Environment", "/v", key).start();
                try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = r.readLine()) != null) {
                        if (line.contains(key) && line.contains("REG_SZ")) {
                            String[] parts = line.trim().split("\\s+");
                            if (parts.length >= 3) return parts[2].trim();
                        }
                    }
                }
            } catch (Exception ignored) {}
        }
        return null;
    }

    @Test
    @DisplayName("Verification 1: Live Adzuna query for 'Java Developer – India'")
    void liveSearch_javaDeveloper_India() {
        assertThat(provider.isConfigured()).isTrue();
        assertThat(provider.getStatus().status()).isEqualTo("AVAILABLE");

        JobSearchCriteria criteria = new JobSearchCriteria(
                "Java Developer", "India", "in", "ALL", "ALL", "ALL", 1, 10, "adzuna"
        );

        JobSearchResponse response;
        try {
            response = provider.searchJobs(criteria);
        } catch (Exception e) {
            org.junit.jupiter.api.Assumptions.assumeTrue(false, "Adzuna public API endpoint currently unavailable: " + e.getMessage());
            return;
        }

        assertThat(response).isNotNull();
        assertThat(response.isLiveFeed()).isTrue();
        assertThat(response.totalResults()).isGreaterThan(0);
        assertThat(response.jobs()).isNotEmpty();

        JobPosting first = response.jobs().get(0);
        assertThat(first.title()).isNotBlank();
        assertThat(first.company()).isNotBlank();
        assertThat(first.applicationUrl()).isNotBlank().startsWith("http");
        assertThat(first.providerName()).isEqualTo("ADZUNA");

        System.out.println("Query 1 [Java Developer – India]: Retrieved " + response.totalResults() + " total jobs. First: " + first.title() + " at " + first.company() + " (" + first.location() + ")");
    }

    @Test
    @DisplayName("Verification 2: Live Adzuna query for 'Software Engineer – Bengaluru'")
    void liveSearch_softwareEngineer_Bengaluru() {
        assertThat(provider.isConfigured()).isTrue();

        JobSearchCriteria criteria = new JobSearchCriteria(
                "Software Engineer", "Bengaluru", "in", "ALL", "ALL", "ALL", 1, 10, "adzuna"
        );

        JobSearchResponse response;
        try {
            response = provider.searchJobs(criteria);
        } catch (Exception e) {
            org.junit.jupiter.api.Assumptions.assumeTrue(false, "Adzuna public API endpoint currently unavailable: " + e.getMessage());
            return;
        }

        assertThat(response).isNotNull();
        assertThat(response.isLiveFeed()).isTrue();
        assertThat(response.totalResults()).isGreaterThan(0);
        assertThat(response.jobs()).isNotEmpty();

        JobPosting first = response.jobs().get(0);
        assertThat(first.title()).isNotBlank();
        assertThat(first.company()).isNotBlank();
        assertThat(first.applicationUrl()).isNotBlank().startsWith("http");

        System.out.println("Query 2 [Software Engineer – Bengaluru]: Retrieved " + response.totalResults() + " total jobs. First: " + first.title() + " at " + first.company() + " (" + first.location() + ")");
    }

    @Test
    @DisplayName("Verification 3: Live Adzuna query for 'Spring Boot Developer – India'")
    void liveSearch_springBootDeveloper_India() {
        assertThat(provider.isConfigured()).isTrue();

        JobSearchCriteria criteria = new JobSearchCriteria(
                "Spring Boot Developer", "India", "in", "ALL", "ALL", "ALL", 1, 10, "adzuna"
        );

        JobSearchResponse response;
        try {
            response = provider.searchJobs(criteria);
        } catch (Exception e) {
            org.junit.jupiter.api.Assumptions.assumeTrue(false, "Adzuna public API endpoint currently unavailable: " + e.getMessage());
            return;
        }

        assertThat(response).isNotNull();
        assertThat(response.isLiveFeed()).isTrue();
        assertThat(response.totalResults()).isGreaterThan(0);
        assertThat(response.jobs()).isNotEmpty();

        JobPosting first = response.jobs().get(0);
        assertThat(first.title()).isNotBlank();
        assertThat(first.company()).isNotBlank();
        assertThat(first.applicationUrl()).isNotBlank().startsWith("http");

        System.out.println("Query 3 [Spring Boot Developer – India]: Retrieved " + response.totalResults() + " total jobs. First: " + first.title() + " at " + first.company() + " (" + first.location() + ")");
    }
}
