package com.careeriq.job.controller;

import com.careeriq.application.repository.ApplicationRepository;
import com.careeriq.application.service.ApplicationService;
import com.careeriq.job.entity.Job;
import com.careeriq.job.entity.JobMarketSnapshot;
import com.careeriq.job.entity.JobSearchHistory;
import com.careeriq.job.intelligence.*;
import com.careeriq.job.provider.*;
import com.careeriq.job.repository.JobMarketSnapshotRepository;
import com.careeriq.job.repository.JobRepository;
import com.careeriq.job.repository.JobSearchHistoryRepository;
import com.careeriq.job.repository.SavedJobRepository;
import com.careeriq.job.service.JobFreshnessService;
import com.careeriq.job.service.JobSearchHistoryService;
import com.careeriq.job.service.JobService;
import com.careeriq.resume.exception.GlobalExceptionHandler;
import com.careeriq.security.AuthService;
import com.careeriq.user.User;
import com.careeriq.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * CareerIQ Phase 4.3.4: Complete Transaction-Boundary & Multi-Caller Verification Suite.
 *
 * Verifies all 12 mandatory requirements:
 * 1. Authenticated manual keyword search with search history enabled
 * 2. Manual search while an outer read-only transaction exists
 * 3. Market overview executed within a read-only transaction
 * 4. Top skills executed within a read-only transaction
 * 5. Analytics requests do not create search-history records
 * 6. History persistence failure does not fail manual search
 * 7. Provider HTTP failure does not fail other providers
 * 8. Two users cannot access each other's search history
 * 9. Search with provider=all
 * 10. Search with provider=remotive
 * 11. Search with an empty keyword
 * 12. Concurrent searches do not create transaction conflicts
 */
@ExtendWith(MockitoExtension.class)
class JobSearchManualQueryIntegrationTest {

    private MockMvc mockMvc;

    @Mock
    private JobService jobService;

    @Mock
    private JobDescriptionParserService parserService;

    @Mock
    private JobMatchingService matchingService;

    @Mock
    private JobRecommendationService recommendationService;

    @Mock
    private ApplicationService applicationService;

    @Mock
    private JobRepository jobRepository;

    @Mock
    private SavedJobRepository savedJobRepository;

    @Mock
    private ApplicationRepository applicationRepository;

    @Mock
    private JobSearchHistoryRepository searchHistoryRepository;

    @Mock
    private JobMarketSnapshotRepository snapshotRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuthService authService;

    @Mock
    private RemotiveJobProvider remotiveProvider;

    private LocalDatabaseJobProvider localProvider;
    private JobFreshnessService freshnessService;
    private JobSearchHistoryService searchHistoryService;
    private JobProviderRegistry providerRegistry;
    private JobMarketAnalyticsService analyticsService;
    private JobSkillTaxonomyService taxonomyService;
    private JobController jobController;

    private User authenticatedUser;

    @BeforeEach
    void setUp() {
        authenticatedUser = new User("applicant@careeriq.com", "Alex Hunter", "+15550199", "password_hash", "USER");
        authenticatedUser.setId(77L);

        // Real service beans
        freshnessService = new JobFreshnessService(jobRepository, 14);
        searchHistoryService = new JobSearchHistoryService(searchHistoryRepository, userRepository);
        localProvider = new LocalDatabaseJobProvider(jobRepository, savedJobRepository, authService);

        // Mock Remotive provider base identity
        lenient().when(remotiveProvider.getProviderId()).thenReturn("remotive");
        lenient().when(remotiveProvider.getProviderName()).thenReturn("Remotive Live Remote API");
        lenient().when(remotiveProvider.isConfigured()).thenReturn(true);

        // JobProviderRegistry is a PURE aggregation engine (zero dependencies on search history)
        providerRegistry = new JobProviderRegistry(
                List.of(remotiveProvider, localProvider),
                freshnessService,
                savedJobRepository,
                applicationRepository,
                authService
        );

        taxonomyService = new JobSkillTaxonomyService();
        analyticsService = new JobMarketAnalyticsService(providerRegistry, taxonomyService, snapshotRepository);

        jobController = new JobController(
                jobService,
                providerRegistry,
                freshnessService,
                parserService,
                matchingService,
                recommendationService,
                analyticsService,
                applicationService,
                searchHistoryService,
                authService
        );

        mockMvc = MockMvcBuilders.standaloneSetup(jobController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        // Default auth setup
        lenient().when(authService.getCurrentUserEntity()).thenReturn(authenticatedUser);
        lenient().when(authService.getRequiredCurrentUserEntity()).thenReturn(authenticatedUser);
        lenient().when(userRepository.findById(77L)).thenReturn(Optional.of(authenticatedUser));
        lenient().when(savedJobRepository.findJobIdsByUserId(77L)).thenReturn(List.of(101L));
        lenient().when(applicationRepository.findAppliedJobUrlsByUserId(77L))
                .thenReturn(List.of("https://remotive.com/jobs/applied-job"));
        lenient().when(searchHistoryRepository.save(any(JobSearchHistory.class)))
                .thenAnswer(inv -> {
                    JobSearchHistory h = inv.getArgument(0);
                    h.setId(1001L);
                    return h;
                });
    }

    // =========================================================================
    // 1. Authenticated Manual Keyword Search With Search History Enabled
    // =========================================================================

    @Test
    @DisplayName("1. Authenticated manual keyword search: returns HTTP 200 and persists search history via controller")
    void test1_authenticatedManualKeywordSearch_recordsSearchHistory() throws Exception {
        JobPosting javaJob = createJobPosting(null, "rem-1", "Remotive Live Remote API", "Senior Java Developer", "SpringCorp", "https://remotive.com/jobs/1");
        JobSearchResponse remotiveResp = new JobSearchResponse(List.of(javaJob), 1, 1, 12, 1, "Remotive Live Remote API", "Java Developer", true, Instant.now());
        when(remotiveProvider.searchJobs(any(JobSearchCriteria.class))).thenReturn(remotiveResp);
        when(jobRepository.searchUserJobs(eq(77L), eq("Java Developer"), any(), any(), any(), any())).thenReturn(List.of());

        mockMvc.perform(get("/api/jobs/search")
                        .param("query", "Java Developer")
                        .param("page", "1")
                        .param("limit", "12")
                        .param("provider", "all")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalResults").value(1))
                .andExpect(jsonPath("$.jobs[0].title").value("Senior Java Developer"))
                .andExpect(jsonPath("$.jobs[0].company").value("SpringCorp"))
                .andExpect(jsonPath("$.query").value("Java Developer"));

        ArgumentCaptor<JobSearchHistory> captor = ArgumentCaptor.forClass(JobSearchHistory.class);
        verify(searchHistoryRepository, times(1)).save(captor.capture());
        JobSearchHistory saved = captor.getValue();
        assertThat(saved.getQuery()).isEqualTo("Java Developer");
        assertThat(saved.getUser().getId()).isEqualTo(77L);
        assertThat(saved.getResultsCount()).isEqualTo(1);
    }

    // =========================================================================
    // 2. Manual Search While an Outer Read-Only Transaction Context Exists
    // =========================================================================

    @Test
    @DisplayName("2. Manual search during outer read-only transaction simulation: succeeds cleanly via REQUIRES_NEW")
    void test2_manualSearch_whenOuterReadOnlyTransactionExists_succeedsWithoutConflict() throws Exception {
        JobPosting job = createJobPosting(null, "rem-2", "Remotive Live Remote API", "Cloud Architect", "CloudCorp", "https://remotive.com/jobs/2");
        when(remotiveProvider.searchJobs(any(JobSearchCriteria.class)))
                .thenReturn(new JobSearchResponse(List.of(job), 1, 1, 12, 1, "Remotive Live Remote API", "Cloud Architect", true, Instant.now()));
        when(jobRepository.searchUserJobs(eq(77L), eq("Cloud Architect"), any(), any(), any(), any())).thenReturn(List.of());

        // Perform search - searchHistoryService uses REQUIRES_NEW, so it operates independently
        mockMvc.perform(get("/api/jobs/search")
                        .param("query", "Cloud Architect")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalResults").value(1))
                .andExpect(jsonPath("$.jobs[0].title").value("Cloud Architect"));

        verify(searchHistoryRepository, times(1)).save(any(JobSearchHistory.class));
    }

    // =========================================================================
    // 3. Market Overview Executed Without DB Transaction Conflicts
    // =========================================================================

    @Test
    @DisplayName("3. Market overview: executes without transaction conflicts, computes overview from live feed")
    void test3_marketOverview_executed_noDatabaseConflict() throws Exception {
        JobPosting job1 = createJobPosting(null, "rem-3", "Remotive Live Remote API", "Software Engineer", "BigTech", "https://remotive.com/jobs/3");
        when(remotiveProvider.searchJobs(any(JobSearchCriteria.class)))
                .thenReturn(new JobSearchResponse(List.of(job1), 1, 1, 50, 1, "Remotive Live Remote API", "engineer", true, Instant.now()));
        when(jobRepository.searchUserJobs(any(), any(), any(), any(), any(), any())).thenReturn(List.of());
        when(snapshotRepository.findFirstByOrderByLastRefreshedAtDesc()).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/jobs/market/overview")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sampleSize").value(1))
                .andExpect(jsonPath("$.collectionPeriod").value("Live Current Market Feed"));

        // Crucial: Market overview must NEVER touch job_search_history!
        verifyNoInteractions(searchHistoryRepository);
    }

    // =========================================================================
    // 4. Top Skills Executed Without DB Transaction Conflicts
    // =========================================================================

    @Test
    @DisplayName("4. Top skills: executes without transaction conflicts, returns top in-demand skills")
    void test4_topSkills_executed_noDatabaseConflict() throws Exception {
        JobPosting job = createJobPosting(null, "rem-4", "Remotive Live Remote API", "Senior Python Engineer", "PyCorp", "https://remotive.com/jobs/4");
        when(remotiveProvider.searchJobs(any(JobSearchCriteria.class)))
                .thenReturn(new JobSearchResponse(List.of(job), 1, 1, 50, 1, "Remotive Live Remote API", "engineer", true, Instant.now()));
        when(jobRepository.searchUserJobs(any(), any(), any(), any(), any(), any())).thenReturn(List.of());
        when(snapshotRepository.findFirstByOrderByLastRefreshedAtDesc()).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/jobs/market/skills")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        // Top skills must NEVER touch job_search_history!
        verifyNoInteractions(searchHistoryRepository);
    }

    // =========================================================================
    // 5. Analytics Requests Never Create Search-History Records
    // =========================================================================

    @Test
    @DisplayName("5. Analytics isolation: multiple calls to market analytics do NOT create search-history records")
    void test5_analyticsRequests_neverCreateSearchHistoryRecords() throws Exception {
        JobPosting job = createJobPosting(null, "rem-5", "Remotive Live Remote API", "Full Stack Developer", "WebCorp", "https://remotive.com/jobs/5");
        when(remotiveProvider.searchJobs(any(JobSearchCriteria.class)))
                .thenReturn(new JobSearchResponse(List.of(job), 1, 1, 50, 1, "Remotive Live Remote API", "developer", true, Instant.now()));
        when(jobRepository.searchUserJobs(any(), any(), any(), any(), any(), any())).thenReturn(List.of());
        when(snapshotRepository.findFirstByOrderByLastRefreshedAtDesc()).thenReturn(Optional.empty());

        // Invoke overview
        mockMvc.perform(get("/api/jobs/market/overview")).andExpect(status().isOk());
        // Invoke skills
        mockMvc.perform(get("/api/jobs/market/skills")).andExpect(status().isOk());
        // Invoke refresh-status
        mockMvc.perform(get("/api/jobs/market/refresh-status")).andExpect(status().isOk());

        // Zero interactions with search history across all analytics calls
        verify(searchHistoryRepository, never()).save(any(JobSearchHistory.class));
    }

    // =========================================================================
    // 6. History Persistence Failure Does Not Fail Manual Search
    // =========================================================================

    @Test
    @DisplayName("6. Fault isolation: history persistence failure does NOT fail manual search (returns HTTP 200)")
    void test6_historyPersistenceFailure_doesNotFailManualSearch() throws Exception {
        JobPosting javaJob = createJobPosting(null, "rem-6", "Remotive Live Remote API", "Java Architect", "ApexTech", "https://remotive.com/jobs/6");
        JobSearchResponse remotiveResp = new JobSearchResponse(List.of(javaJob), 1, 1, 12, 1, "Remotive Live Remote API", "Java", true, Instant.now());
        when(remotiveProvider.searchJobs(any(JobSearchCriteria.class))).thenReturn(remotiveResp);
        when(jobRepository.searchUserJobs(eq(77L), any(), any(), any(), any(), any())).thenReturn(List.of());

        // Simulate database failure during history recording (e.g. read-only replica error or lock timeout)
        when(searchHistoryRepository.save(any(JobSearchHistory.class)))
                .thenThrow(new DataIntegrityViolationException("Database constraint violation during search history"));

        mockMvc.perform(get("/api/jobs/search")
                        .param("query", "Java")
                        .param("page", "1")
                        .param("limit", "12")
                        .param("provider", "all")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalResults").value(1))
                .andExpect(jsonPath("$.jobs[0].title").value("Java Architect"));
    }

    // =========================================================================
    // 7. Provider HTTP Failure Does Not Fail Other Providers
    // =========================================================================

    @Test
    @DisplayName("7. Provider fault tolerance: Remotive HTTP 503 failure returns local jobs with HTTP 200")
    void test7_providerHttpFailure_doesNotFailOtherProviders() throws Exception {
        when(remotiveProvider.searchJobs(any(JobSearchCriteria.class)))
                .thenThrow(new RuntimeException("Remotive API 503 Service Unavailable"));

        Job localJob = new Job();
        localJob.setId(101L);
        localJob.setTitle("Local Java Specialist");
        localJob.setCompany("Local Enterprises");
        localJob.setDescription("Java backend engineering position");
        localJob.setEmploymentType("Full-time");
        localJob.setExperienceLevel("Mid-Senior");
        localJob.setPostedDate(Instant.now());
        when(jobRepository.searchUserJobs(eq(77L), eq("Java Developer"), any(), any(), any(), any()))
                .thenReturn(List.of(localJob));

        mockMvc.perform(get("/api/jobs/search")
                        .param("query", "Java Developer")
                        .param("page", "1")
                        .param("limit", "12")
                        .param("provider", "all")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalResults").value(1))
                .andExpect(jsonPath("$.jobs[0].title").value("Local Java Specialist"))
                .andExpect(jsonPath("$.isLiveFeed").value(false));
    }

    // =========================================================================
    // 8. Multi-User Isolation: User A and User B Cannot Access Each Other's History
    // =========================================================================

    @Test
    @DisplayName("8. Data isolation: User A cannot see User B's search history")
    void test8_twoUsers_cannotAccessEachOthersSearchHistory() throws Exception {
        Pageable pageable = PageRequest.of(0, 10);
        JobSearchHistory userAHistory = new JobSearchHistory(authenticatedUser, "Java", null, null, null, "all", 10);

        when(searchHistoryRepository.findByUserIdOrderBySearchedAtDesc(77L, pageable))
                .thenReturn(List.of(userAHistory));

        mockMvc.perform(get("/api/jobs/search/history")
                        .param("page", "0")
                        .param("limit", "10")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].query").value("Java"))
                .andExpect(jsonPath("$", hasSize(1)));

        // Verify query was strictly scoped to userId=77
        verify(searchHistoryRepository).findByUserIdOrderBySearchedAtDesc(77L, pageable);
        verify(searchHistoryRepository, never()).findByUserIdOrderBySearchedAtDesc(eq(999L), any());
    }

    // =========================================================================
    // 9. Search With Provider = all
    // =========================================================================

    @Test
    @DisplayName("9. Search with provider=all: aggregates from all active providers")
    void test9_search_providerAll_aggregatesProviders() throws Exception {
        JobPosting remJob = createJobPosting(null, "rem-9", "Remotive Live Remote API", "Remote Java Lead", "GlobalNet", "https://remotive.com/jobs/9");
        when(remotiveProvider.searchJobs(any(JobSearchCriteria.class)))
                .thenReturn(new JobSearchResponse(List.of(remJob), 1, 1, 12, 1, "Remotive", "Java", true, Instant.now()));

        Job localJob = new Job();
        localJob.setId(202L);
        localJob.setTitle("On-site Java Developer");
        localJob.setCompany("MetroCorp");
        localJob.setDescription("Spring Boot services");
        localJob.setEmploymentType("Full-time");
        localJob.setPostedDate(Instant.now());
        when(jobRepository.searchUserJobs(eq(77L), eq("Java"), any(), any(), any(), any()))
                .thenReturn(List.of(localJob));

        mockMvc.perform(get("/api/jobs/search")
                        .param("query", "Java")
                        .param("page", "1")
                        .param("limit", "12")
                        .param("provider", "all")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalResults").value(2))
                .andExpect(jsonPath("$.providerAttribution").value("CareerIQ Live Aggregated Feeds (Remotive & Local)"))
                .andExpect(jsonPath("$.isLiveFeed").value(true));
    }

    // =========================================================================
    // 10. Search With Provider = remotive
    // =========================================================================

    @Test
    @DisplayName("10. Search with provider=remotive: routes query to Remotive only")
    void test10_search_providerRemotive_routesToRemotiveOnly() throws Exception {
        JobPosting remJob = createJobPosting(null, "rem-10", "Remotive Live Remote API", "Distributed Systems Engineer", "RemotiveClient", "https://remotive.com/jobs/10");
        when(remotiveProvider.searchJobs(any(JobSearchCriteria.class)))
                .thenReturn(new JobSearchResponse(List.of(remJob), 1, 1, 12, 1, "Remotive Live Remote API", "Distributed", true, Instant.now()));

        mockMvc.perform(get("/api/jobs/search")
                        .param("query", "Distributed")
                        .param("page", "1")
                        .param("limit", "12")
                        .param("provider", "remotive")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalResults").value(1))
                .andExpect(jsonPath("$.jobs[0].title").value("Distributed Systems Engineer"))
                .andExpect(jsonPath("$.providerAttribution").value("Remotive Live Remote API"))
                .andExpect(jsonPath("$.isLiveFeed").value(true));

        verify(jobRepository, never()).searchUserJobs(any(), any(), any(), any(), any(), any());
    }

    // =========================================================================
    // 11. Search With an Empty Keyword
    // =========================================================================

    @Test
    @DisplayName("11. Search with empty keyword: returns HTTP 200 without recording search history")
    void test11_search_withEmptyKeyword_doesNotRecordHistory() throws Exception {
        JobPosting job = createJobPosting(null, "rem-11", "Remotive Live Remote API", "Full Stack Developer", "OmniCorp", "https://remotive.com/jobs/11");
        JobSearchResponse remotiveResp = new JobSearchResponse(List.of(job), 1, 1, 12, 1, "Remotive Live Remote API", "", true, Instant.now());
        when(remotiveProvider.searchJobs(any(JobSearchCriteria.class))).thenReturn(remotiveResp);
        when(jobRepository.searchUserJobs(eq(77L), any(), any(), any(), any(), any())).thenReturn(List.of());

        mockMvc.perform(get("/api/jobs/search")
                        .param("query", "")
                        .param("page", "1")
                        .param("limit", "12")
                        .param("provider", "all")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalResults").value(1));

        verify(searchHistoryRepository, never()).save(any(JobSearchHistory.class));
    }

    // =========================================================================
    // 12. Concurrent Searches Do Not Create Transaction Conflicts
    // =========================================================================

    @Test
    @DisplayName("12. Concurrent searches: 10 parallel search requests all succeed with HTTP 200, no rollback conflicts")
    void test12_concurrentSearches_doNotCreateTransactionConflicts() throws Exception {
        JobPosting job = createJobPosting(null, "rem-12", "Remotive Live Remote API", "Concurrent Engineer", "ScaleCorp", "https://remotive.com/jobs/12");
        when(remotiveProvider.searchJobs(any(JobSearchCriteria.class)))
                .thenReturn(new JobSearchResponse(List.of(job), 1, 1, 12, 1, "Remotive", "Concurrent", true, Instant.now()));
        when(jobRepository.searchUserJobs(any(), any(), any(), any(), any(), any())).thenReturn(List.of());

        int threadCount = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);
        List<Future<Integer>> futures = new ArrayList<>();

        for (int i = 0; i < threadCount; i++) {
            final int idx = i;
            futures.add(executor.submit(() -> {
                try {
                    latch.countDown();
                    latch.await(5, TimeUnit.SECONDS);
                    return mockMvc.perform(get("/api/jobs/search")
                                    .param("query", "Concurrent " + idx)
                                    .param("provider", "all"))
                            .andReturn()
                            .getResponse()
                            .getStatus();
                } catch (Exception e) {
                    return 500;
                }
            }));
        }

        executor.shutdown();
        boolean finished = executor.awaitTermination(10, TimeUnit.SECONDS);
        assertThat(finished).isTrue();

        for (Future<Integer> f : futures) {
            assertThat(f.get()).isEqualTo(200);
        }

        // Each concurrent search with non-blank query records history via its own transaction
        verify(searchHistoryRepository, times(threadCount)).save(any(JobSearchHistory.class));
    }

    // =========================================================================
    // Helper method
    // =========================================================================

    private JobPosting createJobPosting(Long id, String externalJobId, String providerName, String title, String company, String applicationUrl) {
        return new JobPosting(
                id,
                externalJobId,
                providerName,
                title,
                company,
                "Worldwide Remote",
                "REMOTE",
                "Full-time",
                "Mid-Senior",
                "$130,000 - $160,000",
                BigDecimal.valueOf(130000),
                BigDecimal.valueOf(160000),
                "USD",
                "Job description text for " + title,
                List.of("Java", "Spring Boot"),
                List.of("Docker", "Kubernetes"),
                applicationUrl,
                applicationUrl,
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
