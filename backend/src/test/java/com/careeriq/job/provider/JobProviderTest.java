package com.careeriq.job.provider;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class JobProviderTest {

    @Test
    @DisplayName("AdzunaJobProvider should report NOT_CONFIGURED when app-id or app-key is missing")
    void adzuna_whenUnconfigured_reportsNotConfiguredDiagnostics() {
        AdzunaJobProvider provider = new AdzunaJobProvider(true, "", "", "https://api.adzuna.com/v1/api", "us", 5000, 5000);

        assertThat(provider.isConfigured()).isFalse();

        JobProviderStatus status = provider.getStatus();
        assertThat(status.status()).isEqualTo("NOT_CONFIGURED");
        assertThat(status.requiresApiKey()).isTrue();
        assertThat(status.missingCredentials()).contains("ADZUNA_APP_ID", "ADZUNA_APP_KEY");
        assertThat(status.message()).contains("developer.adzuna.com");

        // Search throws clear exception when not configured
        org.assertj.core.api.Assertions.assertThatThrownBy(() ->
                provider.searchJobs(new JobSearchCriteria("java", null, null, "ALL", "ALL", "ALL", 1, 10, "adzuna"))
        ).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Adzuna API credentials are not configured");
    }

    @Test
    @DisplayName("AdzunaJobProvider should report DISABLED when disabled via config")
    void adzuna_whenDisabled_reportsDisabledStatus() {
        AdzunaJobProvider provider = new AdzunaJobProvider(false, "id", "key", "https://api.adzuna.com", "us", 5000, 5000);

        assertThat(provider.isConfigured()).isFalse();
        JobProviderStatus status = provider.getStatus();
        assertThat(status.status()).isEqualTo("DISABLED");
    }

    @Test
    @DisplayName("RemotiveJobProvider should report AVAILABLE and operational")
    void remotive_whenEnabled_reportsAvailable() {
        RemotiveJobProvider provider = new RemotiveJobProvider(true, "https://remotive.com/api", 5000, 5000);

        assertThat(provider.isConfigured()).isTrue();
        JobProviderStatus status = provider.getStatus();
        assertThat(status.status()).isEqualTo("AVAILABLE");
        assertThat(status.requiresApiKey()).isFalse();
        assertThat(status.message()).contains("Remotive remote engineering");
    }

    @Test
    @DisplayName("JobSearchCriteria should enforce default limits and valid pagination")
    void jobSearchCriteria_appliesSensibleDefaults() {
        JobSearchCriteria criteria = new JobSearchCriteria(null, null, null, null, null, null, -1, 100, null);

        assertThat(criteria.page()).isEqualTo(1);
        assertThat(criteria.limit()).isEqualTo(50); // capped at 50
        assertThat(criteria.workArrangement()).isEqualTo("ALL");
        assertThat(criteria.employmentType()).isEqualTo("ALL");
        assertThat(criteria.providerId()).isEqualTo("all");
    }
}
