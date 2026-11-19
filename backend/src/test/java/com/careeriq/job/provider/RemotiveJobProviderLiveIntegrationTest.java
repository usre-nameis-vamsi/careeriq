package com.careeriq.job.provider;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("live")
class RemotiveJobProviderLiveIntegrationTest {

    @Test
    void searchJobs_liveEndpoint_retrievesRealJobsAndUpdatesDiagnostics() {
        RemotiveJobProvider provider = new RemotiveJobProvider(
                true,
                "https://remotive.com/api",
                15000,
                20000
        );

        JobSearchCriteria criteria = new JobSearchCriteria(
                "Java Developer",
                null,
                null,
                null,
                null,
                null,
                1,
                5,
                "remotive"
        );

        JobSearchResponse response = provider.searchJobs(criteria);
        List<JobPosting> jobs = response.jobs();

        System.out.println("=== LIVE REMOTIVE TEST RESULTS ===");
        System.out.println("Total live jobs returned: " + jobs.size());
        if (!jobs.isEmpty()) {
            JobPosting sample = jobs.get(0);
            System.out.println("Sample Job Title: " + sample.title());
            System.out.println("Sample Company: " + sample.company());
            System.out.println("Sample Location: " + sample.location());
            System.out.println("Sample Apply URL: " + sample.applicationUrl());
            System.out.println("Sample Provider: " + sample.providerName());
            System.out.println("Sample Salary: " + sample.salaryRange());
        }

        JobProviderStatus status = provider.getStatus();
        System.out.println("Provider Status: " + status.status());
        System.out.println("HTTP Status: " + status.httpStatus());
        System.out.println("Error Category: " + status.errorCategory());
        System.out.println("Last Success: " + status.lastSuccessfulConnection());
        System.out.println("Attribution: " + response.providerAttribution());
        System.out.println("==================================");

        assertThat(jobs).isNotNull();
        assertThat(status.status()).isEqualTo("AVAILABLE");
        assertThat(status.httpStatus()).isEqualTo(200);
        assertThat(status.lastSuccessfulConnection()).isNotNull();
        assertThat(status.errorCategory()).isEqualTo("NONE");
        assertThat(response.isLiveFeed()).isTrue();

        for (JobPosting job : jobs) {
            assertThat(job.title()).isNotBlank();
            assertThat(job.company()).isNotBlank();
            assertThat(job.applicationUrl()).startsWith("https://remotive.com");
            assertThat(job.providerName()).isIn("REMOTIVE", "Remotive Live Remote API");
        }
    }

    @Test
    void searchJobs_nonExistentQuery_returnsEmptyListWithoutError() {
        RemotiveJobProvider provider = new RemotiveJobProvider(
                true,
                "https://remotive.com/api",
                15000,
                20000
        );

        JobSearchCriteria criteria = new JobSearchCriteria(
                "zyxwvutsrqponmlkjihgfedcba99999",
                null,
                null,
                null,
                null,
                null,
                1,
                5,
                "remotive"
        );

        JobSearchResponse response = provider.searchJobs(criteria);
        List<JobPosting> jobs = response.jobs();

        System.out.println("Non-existent query jobs count: " + jobs.size());
        assertThat(jobs).isEmpty();

        JobProviderStatus status = provider.getStatus();
        assertThat(status.status()).isEqualTo("AVAILABLE");
        assertThat(status.httpStatus()).isEqualTo(200);
    }
}
