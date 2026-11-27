package com.careeriq;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationInfoService;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.Socket;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Phase 5.2.2: Live Local PostgreSQL Connectivity & Flyway Migration Validation")
class PostgresDatabaseHandshakeLiveTest {

    private static String resolveLocalPassword() {
        String pass = System.getenv("DB_PASSWORD");
        if (pass == null || pass.isBlank()) {
            pass = System.getProperty("DB_PASSWORD");
        }
        if (pass == null || pass.isBlank()) {
            // Check Windows HKCU\Environment registry
            try {
                Process process = new ProcessBuilder("reg", "query", "HKCU\\Environment", "/v", "DB_PASSWORD")
                        .redirectErrorStream(true)
                        .start();
                try (var reader = new java.io.BufferedReader(new java.io.InputStreamReader(process.getInputStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        if (line.contains("DB_PASSWORD") && line.contains("REG_SZ")) {
                            String[] parts = line.trim().split("\\s+");
                            if (parts.length >= 3) {
                                pass = parts[2].trim();
                                break;
                            }
                        }
                    }
                }
                process.waitFor();
            } catch (Exception ignored) {}
        }
        return pass;
    }

    private static boolean isLocalPostgresAvailable() {
        try (Socket socket = new Socket("localhost", 5432)) {
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    @Test
    @DisplayName("Should successfully authenticate to local PostgreSQL and validate Flyway schema migrations")
    void testPostgresHandshakeAndFlywayValidation() throws Exception {
        Assumptions.assumeTrue(isLocalPostgresAvailable(), "Local PostgreSQL port 5432 not reachable. Skipping test.");

        String password = resolveLocalPassword();
        Assumptions.assumeTrue(password != null && !password.isBlank(), "DB_PASSWORD not available. Skipping test.");

        String jdbcUrl = "jdbc:postgresql://localhost:5432/careeriq_db";
        String username = "postgres";

        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(jdbcUrl);
        config.setUsername(username);
        config.setPassword(password);
        config.setMaximumPoolSize(2);
        config.setMinimumIdle(1);
        config.setConnectionTimeout(10000);
        config.setPoolName("TestHandshakePool");

        try (HikariDataSource ds = new HikariDataSource(config)) {
            // 1. Verify basic connection and SCRAM-SHA-256 authentication
            try (Connection conn = ds.getConnection();
                 Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery("SELECT current_database(), current_user")) {
                assertTrue(rs.next(), "Database must return connection metadata");
                assertEquals("careeriq_db", rs.getString(1));
                assertEquals("postgres", rs.getString(2));
            }

            // 2. Verify Flyway migrations V1 through V8 are valid and applied
            Flyway flyway = Flyway.configure()
                    .dataSource(ds)
                    .locations("classpath:db/migration")
                    .baselineOnMigrate(true)
                    .validateOnMigrate(true)
                    .ignoreMigrationPatterns("*:pending")
                    .load();

            MigrationInfoService infoService = flyway.info();
            MigrationInfo[] applied = infoService.applied();

            assertTrue(applied.length >= 8, "Expected at least 8 applied Flyway migrations, found: " + applied.length);

            for (MigrationInfo info : applied) {
                assertEquals("SUCCESS", info.getState().name(),
                        "Migration " + info.getVersion() + " (" + info.getDescription() + ") should be in SUCCESS state");
            }

            // 3. Ensure validate() completes without migration discrepancies
            assertDoesNotThrow(flyway::validate, "Flyway schema validation should pass with 0 discrepancies");
        }
    }
}
