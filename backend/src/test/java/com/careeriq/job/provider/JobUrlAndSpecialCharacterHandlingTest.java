package com.careeriq.job.provider;

import com.careeriq.job.entity.Job;
import com.careeriq.job.repository.JobRepository;
import com.careeriq.job.service.JobFreshnessService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

class JobUrlAndSpecialCharacterHandlingTest {

    private final AdzunaJobProvider adzunaProvider = new AdzunaJobProvider(
            true, "test-app-id", "test-app-key", "https://api.adzuna.com/v1/api", "in", 5000, 5000
    );

    private final RemotiveJobProvider remotiveProvider = new RemotiveJobProvider(
            true, "https://remotive.com/api", 5000, 5000
    );

    @Test
    @DisplayName("Adzuna search URI construction encodes special characters without query parameter splitting")
    void adzuna_uriConstruction_encodesSpecialCharactersCorrectly() {
        // Test title 1: R&D/PRODUCT DVL ENGINEER II
        JobSearchCriteria c1 = new JobSearchCriteria(
                "R&D/PRODUCT DVL ENGINEER II", "Bengaluru, Karnataka", "in", "HYBRID", "Full-time", "Mid-Senior", 1, 12, "adzuna"
        );
        URI uri1 = adzunaProvider.buildSearchUri(c1);
        String queryStr1 = uri1.getRawQuery();

        // Must encode '&' as %26 and '/' as %2F
        assertThat(queryStr1).contains("what=R%26D%2FPRODUCT%20DVL%20ENGINEER%20II");
        assertThat(queryStr1).contains("where=Bengaluru%2C%20Karnataka");
        // Ensure '&' was not treated as a raw separator creating an orphan parameter
        String[] params1 = queryStr1.split("&");
        assertThat(params1).anyMatch(p -> p.startsWith("what=R%26D%2FPRODUCT%20DVL%20ENGINEER%20II"));
        assertThat(params1).noneMatch(p -> p.startsWith("D/PRODUCT"));

        // Test title 2: Senior Java Developer
        JobSearchCriteria c2 = new JobSearchCriteria(
                "Senior Java Developer", "Hyderabad", "in", "ALL", "ALL", "ALL", 1, 12, "adzuna"
        );
        URI uri2 = adzunaProvider.buildSearchUri(c2);
        assertThat(uri2.getRawQuery()).contains("what=Senior%20Java%20Developer");

        // Test title 3: C++ Software Engineer
        JobSearchCriteria c3 = new JobSearchCriteria(
                "C++ Software Engineer", "ALL", "in", "ALL", "ALL", "ALL", 1, 12, "adzuna"
        );
        URI uri3 = adzunaProvider.buildSearchUri(c3);
        // Literal '+' must be encoded as %2B
        assertThat(uri3.getRawQuery()).contains("what=C%2B%2B%20Software%20Engineer");

        // Test title 4: Full-Stack Developer (Java/Angular)
        JobSearchCriteria c4 = new JobSearchCriteria(
                "Full-Stack Developer (Java/Angular)", "Pune", "in", "ALL", "ALL", "ALL", 1, 12, "adzuna"
        );
        URI uri4 = adzunaProvider.buildSearchUri(c4);
        assertThat(uri4.getRawQuery()).contains("what=Full-Stack%20Developer%20%28Java%2FAngular%29");

        // Test title 5: DevOps Engineer - AWS & Azure
        JobSearchCriteria c5 = new JobSearchCriteria(
                "DevOps Engineer - AWS & Azure", "ALL", "in", "ALL", "ALL", "ALL", 1, 12, "adzuna"
        );
        URI uri5 = adzunaProvider.buildSearchUri(c5);
        assertThat(uri5.getRawQuery()).contains("what=DevOps%20Engineer%20-%20AWS%20%26%20Azure");

        // Test title 6: Software Engineer, Backend
        JobSearchCriteria c6 = new JobSearchCriteria(
                "Software Engineer, Backend", "India", "in", "ALL", "ALL", "ALL", 1, 12, "adzuna"
        );
        URI uri6 = adzunaProvider.buildSearchUri(c6);
        assertThat(uri6.getRawQuery()).contains("what=Software%20Engineer%2C%20Backend");
    }

    @Test
    @DisplayName("Adzuna sanitizeUrl unescapes &amp; and preserves authentic redirect parameters")
    void adzuna_sanitizeUrl_unescapesEntitiesAndPreservesTrackingParams() {
        String inputUrl = "https://www.adzuna.in/land/ad/4912345678?se=abc123xyz&amp;utm_medium=api&amp;v=1";
        String sanitized = adzunaProvider.sanitizeUrl(inputUrl);

        assertThat(sanitized).isEqualTo("https://www.adzuna.in/land/ad/4912345678?se=abc123xyz&utm_medium=api&v=1");
        assertThat(sanitized).doesNotContain("&amp;");
    }

    @Test
    @DisplayName("Adzuna sanitizeUrl rejects generic homepage and fallback search URLs")
    void adzuna_sanitizeUrl_rejectsGenericFallbacks() {
        assertThat(adzunaProvider.sanitizeUrl("https://careeriq.com/jobs")).isNull();
        assertThat(adzunaProvider.sanitizeUrl("http://careeriq.com/jobs")).isNull();
        assertThat(adzunaProvider.sanitizeUrl("https://remotive.com")).isNull();
        assertThat(adzunaProvider.sanitizeUrl("https://remotive.com/")).isNull();
        assertThat(adzunaProvider.sanitizeUrl("https://www.adzuna.in")).isNull();
        assertThat(adzunaProvider.sanitizeUrl("https://www.adzuna.in/")).isNull();
        assertThat(adzunaProvider.sanitizeUrl("https://www.adzuna.com")).isNull();
        assertThat(adzunaProvider.sanitizeUrl("https://api.adzuna.com")).isNull();
        assertThat(adzunaProvider.sanitizeUrl("")).isNull();
        assertThat(adzunaProvider.sanitizeUrl("   ")).isNull();
        assertThat(adzunaProvider.sanitizeUrl(null)).isNull();
        assertThat(adzunaProvider.sanitizeUrl("ftp://invalid-protocol.com")).isNull();
    }

    @Test
    @DisplayName("Remotive sanitizeUrl preserves authentic job vacancy URLs and rejects homepage fallback")
    void remotive_sanitizeUrl_preservesAuthenticVacancyUrls() {
        String authenticUrl = "https://remotive.com/job/senior-java-developer-12345";
        assertThat(remotiveProvider.sanitizeUrl(authenticUrl)).isEqualTo(authenticUrl);

        // Homepage must be rejected
        assertThat(remotiveProvider.sanitizeUrl("https://remotive.com")).isNull();
        assertThat(remotiveProvider.sanitizeUrl("https://remotive.com/")).isNull();
        assertThat(remotiveProvider.sanitizeUrl("")).isNull();
        assertThat(remotiveProvider.sanitizeUrl(null)).isNull();
    }

    @Test
    @DisplayName("JobFreshnessService syncOrPersist updates existing job with newly verified authentic application URL")
    void freshnessService_updatesExistingJobWithAuthenticUrl() {
        JobRepository mockRepo = Mockito.mock(JobRepository.class);
        JobFreshnessService service = new JobFreshnessService(mockRepo, 14);

        Job existingDbJob = new Job(
                "R&D/PRODUCT DVL ENGINEER II",
                "Deutsche Bank",
                "Description",
                "Java",
                "Spring",
                "Bengaluru",
                "Full-time",
                "Mid-Senior",
                "₹30 LPA",
                null // initially null applicationUrl
        );
        existingDbJob.setId(99L);
        existingDbJob.setProviderName("ADZUNA");
        existingDbJob.setExternalJobId("ext-99");
        existingDbJob.setCanonicalUrl(null);

        when(mockRepo.findById(99L)).thenReturn(Optional.of(existingDbJob));
        when(mockRepo.save(any(Job.class))).thenAnswer(invocation -> invocation.getArgument(0));

        JobPosting livePosting = new JobPosting(
                99L,
                "ext-99",
                "ADZUNA",
                "R&D/PRODUCT DVL ENGINEER II",
                "Deutsche Bank",
                "Bengaluru",
                "HYBRID",
                "Full-time",
                "Mid-Senior",
                "₹30 LPA",
                null,
                null,
                "INR",
                "Description",
                List.of("Java"),
                List.of("Spring"),
                "https://www.adzuna.in/land/ad/4912345678?se=xyz&amp;utm_source=adzuna",
                "https://www.adzuna.in/land/ad/4912345678",
                null,
                Instant.now(),
                null,
                Instant.now(),
                "ACTIVE",
                false,
                false
        );

        Job synced = service.syncOrPersist(livePosting);

        assertThat(synced.getApplicationUrl())
                .isEqualTo("https://www.adzuna.in/land/ad/4912345678?se=xyz&utm_source=adzuna");
        assertThat(synced.getCanonicalUrl())
                .isEqualTo("https://www.adzuna.in/land/ad/4912345678");
    }

    @Test
    @DisplayName("JobFreshnessService syncOrPersist ignores generic fallback URLs when persisting")
    void freshnessService_ignoresGenericFallbackUrls() {
        JobRepository mockRepo = Mockito.mock(JobRepository.class);
        JobFreshnessService service = new JobFreshnessService(mockRepo, 14);

        when(mockRepo.save(any(Job.class))).thenAnswer(invocation -> invocation.getArgument(0));

        JobPosting fallbackPosting = new JobPosting(
                null,
                "ext-100",
                "EXTERNAL",
                "DevOps Engineer - AWS & Azure",
                "CloudOps",
                "Remote",
                "REMOTE",
                "Full-time",
                "Senior",
                "$140,000",
                null,
                null,
                "USD",
                "Description",
                List.of("AWS", "Azure"),
                List.of(),
                "https://careeriq.com/jobs", // Fallback URL
                "https://remotive.com",     // Homepage URL
                null,
                Instant.now(),
                null,
                Instant.now(),
                "ACTIVE",
                false,
                false
        );

        Job persisted = service.syncOrPersist(fallbackPosting);

        // Neither generic fallback URL should be persisted as applicationUrl
        assertThat(persisted.getApplicationUrl()).isNull();
        assertThat(persisted.getCanonicalUrl()).isNull();
    }
}
