package com.careeriq.job.service;

import com.careeriq.job.provider.JobPosting;
import com.careeriq.job.repository.JobRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class JobFreshnessServiceTest {

    private JobRepository jobRepository;
    private JobFreshnessService freshnessService;

    @BeforeEach
    void setUp() {
        jobRepository = Mockito.mock(JobRepository.class);
        freshnessService = new JobFreshnessService(jobRepository, 14);
    }

    @Test
    @DisplayName("evaluateStatus should return EXPIRED when expires_at is in the past")
    void evaluateStatus_whenExpired_returnsExpired() {
        Instant past = Instant.now().minus(Duration.ofDays(2));
        String status = freshnessService.evaluateStatus(Instant.now(), past);
        assertThat(status).isEqualTo("EXPIRED");
    }

    @Test
    @DisplayName("evaluateStatus should return STALE when last verified > 14 days ago")
    void evaluateStatus_whenLastVerifiedOld_returnsStale() {
        Instant old = Instant.now().minus(Duration.ofDays(20));
        String status = freshnessService.evaluateStatus(old, null);
        assertThat(status).isEqualTo("STALE");
    }

    @Test
    @DisplayName("evaluateStatus should return ACTIVE when last verified is recent")
    void evaluateStatus_whenRecentlyVerified_returnsActive() {
        Instant recent = Instant.now().minus(Duration.ofHours(3));
        String status = freshnessService.evaluateStatus(recent, null);
        assertThat(status).isEqualTo("ACTIVE");
    }

    @Test
    @DisplayName("deduplicate should filter duplicate jobs sharing the same canonical URL")
    void deduplicate_whenDuplicateUrlsPresent_keepsOnlyFirst() {
        JobPosting j1 = new JobPosting(1L, "101", "REMOTIVE", "Java Engineer", "Acme", "Remote", "REMOTE", "Full-time", "Senior", "$120k", null, null, "USD", "Desc", List.of(), List.of(), "https://acme.com/jobs/1?utm_source=feed", "https://acme.com/jobs/1", null, Instant.now(), null, Instant.now(), "ACTIVE", false, false);
        JobPosting j2 = new JobPosting(2L, "102", "ADZUNA", "Java Engineer", "Acme", "Remote", "REMOTE", "Full-time", "Senior", "$120k", null, null, "USD", "Desc", List.of(), List.of(), "https://acme.com/jobs/1?utm_campaign=adzuna", "https://acme.com/jobs/1", null, Instant.now(), null, Instant.now(), "ACTIVE", false, false);

        List<JobPosting> result = freshnessService.deduplicate(List.of(j1, j2));
        assertThat(result).hasSize(1);
        assertThat(result.get(0).externalJobId()).isEqualTo("101");
    }
}
