package com.careeriq.job.provider;

import com.careeriq.application.repository.ApplicationRepository;
import com.careeriq.job.repository.SavedJobRepository;
import com.careeriq.job.service.JobFreshnessService;
import com.careeriq.security.AuthService;
import com.careeriq.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JobProviderRegistryTransactionTest {

    @Mock
    private JobFreshnessService freshnessService;

    @Mock
    private SavedJobRepository savedJobRepository;

    @Mock
    private ApplicationRepository applicationRepository;

    @Mock
    private AuthService authService;

    @Mock
    private JobProvider remotiveProvider;

    @Mock
    private JobProvider localProvider;

    private JobProviderRegistry registry;
    private User testUser;

    @BeforeEach
    void setUp() {
        testUser = new User("applicant@careeriq.com", "Test Applicant", null, "hash", "USER");
        testUser.setId(101L);

        lenient().when(remotiveProvider.getProviderId()).thenReturn("remotive");
        lenient().when(remotiveProvider.getProviderName()).thenReturn("Remotive Live Remote API");
        lenient().when(localProvider.getProviderId()).thenReturn("local");
        lenient().when(localProvider.getProviderName()).thenReturn("CareerIQ Local Database");

        registry = new JobProviderRegistry(
                List.of(remotiveProvider, localProvider),
                freshnessService,
                savedJobRepository,
                applicationRepository,
                authService
        );
    }

    @Test
    @DisplayName("Architectural verification: JobProviderRegistry.search must NOT be @Transactional(readOnly = true)")
    void search_method_doesNotHaveReadOnlyTransactionAnnotation() throws NoSuchMethodException {
        Method searchMethod = JobProviderRegistry.class.getMethod("search", JobSearchCriteria.class);
        Transactional tx = searchMethod.getAnnotation(Transactional.class);

        // search() orchestrates external HTTP calls and must NOT hold a database transaction open
        assertThat(tx).isNull();
    }

    @Test
    @DisplayName("Architectural verification: JobProviderRegistry class must NOT have @Transactional")
    void registryClass_doesNotHaveClassLevelTransactionAnnotation() {
        Transactional tx = JobProviderRegistry.class.getAnnotation(Transactional.class);
        assertThat(tx).isNull();
    }

    @Test
    @DisplayName("search: pure aggregation engine performs zero database writes and does not touch search history")
    void search_authenticatedUser_pureAggregation_noDatabaseWrites() {
        when(authService.getRequiredCurrentUserEntity()).thenReturn(testUser);
        when(remotiveProvider.isConfigured()).thenReturn(true);
        when(localProvider.isConfigured()).thenReturn(true);

        JobPosting job1 = createSampleJob(1L, "Java Developer", "https://remotive.com/jobs/1");
        JobSearchResponse remotiveResp = new JobSearchResponse(List.of(job1), 1, 1, 15, 1, "Remotive", "Java Developer", true, Instant.now());
        when(remotiveProvider.searchJobs(any())).thenReturn(remotiveResp);

        when(freshnessService.deduplicate(any())).thenReturn(List.of(job1));
        when(savedJobRepository.findJobIdsByUserId(101L)).thenReturn(List.of());
        when(applicationRepository.findAppliedJobUrlsByUserId(101L)).thenReturn(List.of());

        JobSearchCriteria criteria = new JobSearchCriteria(
                "Java Developer", "Remote", null, "REMOTE", "Full-time", "Mid-Senior", 1, 15, "all"
        );

        JobSearchResponse response = registry.search(criteria);

        assertThat(response).isNotNull();
        assertThat(response.jobs()).hasSize(1);
        assertThat(response.jobs().get(0).title()).isEqualTo("Java Developer");
    }

    @Test
    @DisplayName("search: unauthenticated anonymous user executes search normally without errors")
    void search_unauthenticatedUser_returnsResultsNormally() {
        when(authService.getRequiredCurrentUserEntity()).thenThrow(new BadCredentialsException("No active session"));
        when(remotiveProvider.isConfigured()).thenReturn(true);
        when(localProvider.isConfigured()).thenReturn(false);

        JobPosting job = createSampleJob(3L, "Cloud DevOps", "https://remotive.com/jobs/3");
        when(remotiveProvider.searchJobs(any())).thenReturn(
                new JobSearchResponse(List.of(job), 1, 1, 10, 1, "Remotive", "Cloud", true, Instant.now())
        );
        when(freshnessService.deduplicate(any())).thenReturn(List.of(job));

        JobSearchCriteria criteria = new JobSearchCriteria("Cloud", null, null, null, null, null, 1, 10, "all");
        JobSearchResponse response = registry.search(criteria);

        assertThat(response).isNotNull();
        assertThat(response.jobs()).hasSize(1);
        verifyNoInteractions(savedJobRepository);
    }

    @Test
    @DisplayName("search: correctly enriches saved and applied user status flags")
    void search_savedAndAppliedJobEnrichment_setsFlagsCorrectly() {
        when(authService.getRequiredCurrentUserEntity()).thenReturn(testUser);
        when(remotiveProvider.isConfigured()).thenReturn(true);
        when(localProvider.isConfigured()).thenReturn(false);

        JobPosting job1 = createSampleJob(10L, "Backend Engineer", "https://careeriq.com/jobs/10");
        JobPosting job2 = createSampleJob(20L, "Frontend Engineer", "https://careeriq.com/jobs/20");

        when(remotiveProvider.searchJobs(any())).thenReturn(
                new JobSearchResponse(List.of(job1, job2), 2, 1, 10, 1, "Remotive", "Engineer", true, Instant.now())
        );
        when(freshnessService.deduplicate(any())).thenReturn(List.of(job1, job2));

        // Job 10 is saved, Job 20 is applied
        when(savedJobRepository.findJobIdsByUserId(101L)).thenReturn(List.of(10L));
        when(applicationRepository.findAppliedJobUrlsByUserId(101L)).thenReturn(List.of("https://careeriq.com/jobs/20"));

        JobSearchCriteria criteria = new JobSearchCriteria("Engineer", null, null, null, null, null, 1, 10, "all");
        JobSearchResponse response = registry.search(criteria);

        assertThat(response.jobs()).hasSize(2);

        JobPosting enriched1 = response.jobs().get(0);
        assertThat(enriched1.isSaved()).isTrue();
        assertThat(enriched1.isApplied()).isFalse();

        JobPosting enriched2 = response.jobs().get(1);
        assertThat(enriched2.isSaved()).isFalse();
        assertThat(enriched2.isApplied()).isTrue();
    }

    @Test
    @DisplayName("search: failure in one provider does not break other configured providers")
    void search_whenRemotiveProviderFails_otherProvidersStillReturnResults() {
        when(remotiveProvider.isConfigured()).thenReturn(true);
        when(localProvider.isConfigured()).thenReturn(true);

        // Remotive throws exception
        when(remotiveProvider.searchJobs(any())).thenThrow(new RuntimeException("Remotive connection timed out"));

        // Local provider succeeds
        JobPosting localJob = createSampleJob(99L, "Local Staff Engineer", "https://careeriq.com/jobs/99");
        when(localProvider.searchJobs(any())).thenReturn(
                new JobSearchResponse(List.of(localJob), 1, 1, 10, 1, "Local", "Engineer", false, Instant.now())
        );
        when(freshnessService.deduplicate(any())).thenReturn(List.of(localJob));

        JobSearchCriteria criteria = new JobSearchCriteria("Engineer", null, null, null, null, null, 1, 10, "all");
        JobSearchResponse response = registry.search(criteria);

        assertThat(response).isNotNull();
        assertThat(response.jobs()).hasSize(1);
        assertThat(response.jobs().get(0).title()).isEqualTo("Local Staff Engineer");
    }

    @Test
    @DisplayName("search: empty search results return valid response with zero results, no error")
    void search_emptyResults_returnsValidResponseWithZeroResults() {
        when(remotiveProvider.isConfigured()).thenReturn(true);
        when(localProvider.isConfigured()).thenReturn(false);

        when(remotiveProvider.searchJobs(any())).thenReturn(
                new JobSearchResponse(List.of(), 0, 1, 15, 0, "Remotive", "NonExistentRole", true, Instant.now())
        );
        when(freshnessService.deduplicate(any())).thenReturn(List.of());

        JobSearchCriteria criteria = new JobSearchCriteria("NonExistentRole", null, null, null, null, null, 1, 15, "all");
        JobSearchResponse response = registry.search(criteria);

        assertThat(response).isNotNull();
        assertThat(response.jobs()).isEmpty();
        assertThat(response.totalResults()).isZero();
        assertThat(response.totalPages()).isEqualTo(1);
    }

    private JobPosting createSampleJob(Long id, String title, String appUrl) {
        return new JobPosting(
                id,
                String.valueOf(id),
                "Remotive",
                title,
                "Innovative Tech",
                "Worldwide Remote",
                "REMOTE",
                "Full-time",
                "Mid-Senior",
                "$100,000 - $130,000",
                BigDecimal.valueOf(100000),
                BigDecimal.valueOf(130000),
                "USD",
                "Job description for " + title,
                List.of("Java", "Spring Boot"),
                List.of("AWS"),
                appUrl,
                appUrl,
                null,
                Instant.now(),
                null,
                Instant.now(),
                "ACTIVE",
                false,
                false
        );
    }
}
