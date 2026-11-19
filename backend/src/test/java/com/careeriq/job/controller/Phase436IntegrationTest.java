package com.careeriq.job.controller;

import com.careeriq.application.dto.ApplicationDto;
import com.careeriq.application.entity.Application;
import com.careeriq.application.entity.ApplicationStage;
import com.careeriq.application.repository.ApplicationHistoryRepository;
import com.careeriq.application.repository.ApplicationRepository;
import com.careeriq.application.service.ApplicationService;
import com.careeriq.job.dto.JobPostingApplyRequest;
import com.careeriq.job.entity.Job;
import com.careeriq.job.entity.SavedJob;
import com.careeriq.job.intelligence.JobDescriptionParserService;
import com.careeriq.job.intelligence.JobMatchAnalysisResultDto;
import com.careeriq.job.intelligence.JobMatchingService;
import com.careeriq.job.intelligence.JobSkillTaxonomyService;
import com.careeriq.job.provider.JobPosting;
import com.careeriq.job.provider.JobProviderRegistry;
import com.careeriq.job.provider.JobSearchCriteria;
import com.careeriq.job.provider.JobSearchResponse;
import com.careeriq.job.repository.JobMatchAnalysisRepository;
import com.careeriq.job.repository.JobRepository;
import com.careeriq.job.repository.SavedJobRepository;
import com.careeriq.job.service.JobFreshnessService;
import com.careeriq.job.service.JobService;
import com.careeriq.resume.entity.Resume;
import com.careeriq.resume.repository.ResumeRepository;
import com.careeriq.security.AuthService;
import com.careeriq.user.User;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class Phase436IntegrationTest {

    @Mock
    private JobRepository jobRepository;

    @Mock
    private SavedJobRepository savedJobRepository;

    @Mock
    private ApplicationRepository applicationRepository;

    @Mock
    private ApplicationHistoryRepository historyRepository;

    @Mock
    private ResumeRepository resumeRepository;

    @Mock
    private JobMatchAnalysisRepository matchAnalysisRepository;

    @Mock
    private AuthService authService;

    private ApplicationService applicationService;
    private JobFreshnessService freshnessService;
    private JobService jobService;
    private JobSkillTaxonomyService taxonomyService;
    private JobDescriptionParserService parserService;
    private JobMatchingService matchingService;
    private JobProviderRegistry providerRegistry;

    private User testUser;
    private Resume testResume;

    @BeforeEach
    void setUp() {
        testUser = new User("test@careeriq.com", "Tester", null, "hash", "USER");
        testUser.setId(42L);

        testResume = new Resume(
                "My Resume", "Jane Candidate", "jane@test.com", "555-1234",
                "Senior Java Engineer", "Experienced engineer",
                "Java, Spring Boot, PostgreSQL, Docker, AWS, Git", 5, "B.S. in Computer Science"
        );
        testResume.setId(7L);
        testResume.setUser(testUser);
        testResume.setExtractedText("Experienced Senior Java Developer with Spring Boot, PostgreSQL, Docker, AWS, and Git.");

        lenient().when(authService.getRequiredCurrentUserEntity()).thenReturn(testUser);

        applicationService = new ApplicationService(
                applicationRepository, historyRepository, jobRepository, resumeRepository, authService
        );

        freshnessService = new JobFreshnessService(jobRepository, 14);

        jobService = new JobService(jobRepository, savedJobRepository, authService);

        taxonomyService = new JobSkillTaxonomyService();
        parserService = new JobDescriptionParserService(null, taxonomyService);

        matchingService = new JobMatchingService(
                resumeRepository, jobRepository, matchAnalysisRepository,
                parserService, taxonomyService, authService
        );

        providerRegistry = new JobProviderRegistry(
                List.of(), freshnessService, savedJobRepository, applicationRepository, authService
        );
    }

    // =========================================================================
    // ISSUE 1: APPLICATION CREATION & DUPLICATE PREVENTION WITH REAL EMPLOYER URL
    // =========================================================================

    @Test
    @DisplayName("Issue 1: createOrUpdateApplicationForJob creates new application when none exists")
    void issue1_createApplication_newRecord() {
        Job job = new Job("Backend Engineer", "Remotive Corp", "Desc", "Java", "Docker", "Remote", "Full-time", "Senior", "$150k", "https://remotive.com/apply/123");
        job.setId(100L);

        when(jobRepository.findAccessibleJobById(100L, 42L)).thenReturn(Optional.of(job));
        when(resumeRepository.findByIdAndUserId(7L, 42L)).thenReturn(Optional.of(testResume));
        when(applicationRepository.findByUserIdAndJobId(42L, 100L)).thenReturn(Optional.empty());

        ArgumentCaptor<Application> appCaptor = ArgumentCaptor.forClass(Application.class);
        when(applicationRepository.save(appCaptor.capture())).thenAnswer(invocation -> {
            Application a = invocation.getArgument(0);
            a.setId(901L);
            return a;
        });

        ApplicationDto result = applicationService.createOrUpdateApplicationForJob(
                100L, "Remotive Corp", "Backend Engineer",
                "https://remotive.com/apply/123", 7L, "$150k", "recruiter@remotive.com", "Applying via CareerIQ"
        );

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(901L);
        assertThat(result.getJobUrl()).isEqualTo("https://remotive.com/apply/123");
        assertThat(result.getCurrentStage()).isEqualTo(ApplicationStage.APPLIED);
        verify(historyRepository, times(1)).save(any());
    }

    @Test
    @DisplayName("Issue 1: createOrUpdateApplicationForJob prevents duplicate rows when already applied")
    void issue1_createApplication_updatesExisting_noDuplicates() {
        Job job = new Job("Backend Engineer", "Remotive Corp", "Desc", "Java", "Docker", "Remote", "Full-time", "Senior", "$150k", "https://remotive.com/apply/123");
        job.setId(100L);

        Application existingApp = new Application(
                "Remotive Corp", "Backend Engineer", "https://remotive.com/apply/123",
                ApplicationStage.APPLIED, "$140k", null, "Initial draft", null
        );
        existingApp.setId(555L);
        existingApp.setUser(testUser);
        existingApp.setJob(job);

        when(jobRepository.findAccessibleJobById(100L, 42L)).thenReturn(Optional.of(job));
        when(resumeRepository.findByIdAndUserId(7L, 42L)).thenReturn(Optional.of(testResume));
        when(applicationRepository.findByUserIdAndJobId(42L, 100L)).thenReturn(Optional.of(existingApp));
        when(applicationRepository.save(any(Application.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ApplicationDto result = applicationService.createOrUpdateApplicationForJob(
                100L, "Remotive Corp", "Backend Engineer",
                "https://remotive.com/apply/123", 7L, "$160k", "newrecruiter@remotive.com", "Updated submission"
        );

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(555L); // Same ID, updated in-place!
        assertThat(result.getExpectedSalary()).isEqualTo("$160k");
        assertThat(result.getNotes()).isEqualTo("Updated submission");
        // Must NOT create another history record for existing
        verify(historyRepository, never()).save(any());
    }

    // =========================================================================
    // ISSUE 2: BOOKMARKING EXTERNAL REMOTIVE JOBS & USER STATE ENRICHMENT
    // =========================================================================

    @Test
    @DisplayName("Issue 2: syncOrPersist creates global job entity for Remotive posting")
    void issue2_syncOrPersist_savesExternalJob() {
        JobPosting posting = new JobPosting(
                null, "rem-999", "REMOTIVE", "Cloud Architect", "CloudScale",
                "Worldwide Remote", "REMOTE", "Full-time", "Senior",
                "$180,000", BigDecimal.valueOf(180000), null, "USD",
                "Cloud infrastructure role", List.of("AWS", "Kubernetes"), List.of("Terraform"),
                "https://remotive.com/jobs/999", "https://remotive.com/jobs/999", null,
                Instant.now(), null, Instant.now(), "ACTIVE", false, false
        );

        when(jobRepository.findByProviderNameAndExternalJobId("REMOTIVE", "rem-999")).thenReturn(Optional.empty());
        when(jobRepository.findByCanonicalUrl("https://remotive.com/jobs/999")).thenReturn(Optional.empty());

        Job savedEntity = new Job("Cloud Architect", "CloudScale", "Cloud infrastructure role", "AWS, Kubernetes", "Terraform", "Worldwide Remote", "Full-time", "Senior", "$180,000", "https://remotive.com/jobs/999");
        savedEntity.setId(888L);
        savedEntity.setProviderName("REMOTIVE");
        savedEntity.setExternalJobId("rem-999");
        savedEntity.setCanonicalUrl("https://remotive.com/jobs/999");

        when(jobRepository.save(any(Job.class))).thenReturn(savedEntity);

        Job persistent = freshnessService.syncOrPersist(posting);
        assertThat(persistent).isNotNull();
        assertThat(persistent.getId()).isEqualTo(888L);
        assertThat(persistent.getProviderName()).isEqualTo("REMOTIVE");
    }

    @Test
    @DisplayName("Issue 2: enrichWithUserState links bookmarked external Remotive job with isSaved=true and DB ID")
    void issue2_enrichWithUserState_externalJobEnriched() {
        Job bookmarkedJob = new Job("Cloud Architect", "CloudScale", "Desc", "AWS", "Terraform", "Remote", "Full-time", "Senior", "$180k", "https://remotive.com/jobs/999");
        bookmarkedJob.setId(888L);
        bookmarkedJob.setProviderName("REMOTIVE");
        bookmarkedJob.setExternalJobId("rem-999");
        bookmarkedJob.setCanonicalUrl("https://remotive.com/jobs/999");
        bookmarkedJob.setApplicationUrl("https://remotive.com/jobs/999");

        SavedJob sj = new SavedJob(testUser, bookmarkedJob);
        sj.setId(11L);

        when(savedJobRepository.findJobIdsByUserId(42L)).thenReturn(List.of(888L));
        when(savedJobRepository.findByUserIdWithJob(42L)).thenReturn(List.of(sj));
        when(applicationRepository.findAppliedJobUrlsByUserId(42L)).thenReturn(List.of());

        // Live incoming job from Remotive search has id == null
        JobPosting liveRemotiveJob = new JobPosting(
                null, "rem-999", "REMOTIVE", "Cloud Architect", "CloudScale",
                "Worldwide Remote", "REMOTE", "Full-time", "Senior",
                "$180,000", null, null, "USD",
                "Desc", List.of("AWS"), List.of(),
                "https://remotive.com/jobs/999", "https://remotive.com/jobs/999", null,
                Instant.now(), null, Instant.now(), "ACTIVE", false, false
        );

        List<JobPosting> enriched = invokeEnrichWithUserState(List.of(liveRemotiveJob), testUser);
        assertThat(enriched).hasSize(1);
        JobPosting result = enriched.get(0);
        assertThat(result.isSaved()).isTrue();
        assertThat(result.id()).isEqualTo(888L); // Resolved to DB ID!
    }

    // =========================================================================
    // ISSUE 3: AI RESUME MATCHING ENGINE SAFETY & DETERMINISTIC ATS FIT
    // =========================================================================

    @Test
    @DisplayName("Issue 3: matchResumeWithDescription succeeds deterministically without NPE or API dependency")
    void issue3_matchResumeWithDescription_deterministicSuccess() {
        when(resumeRepository.findByIdAndUserId(7L, 42L)).thenReturn(Optional.of(testResume));
        when(matchAnalysisRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        String rawJd = """
            Senior Java Backend Engineer
            Company: FinTech Global
            Requirements:
            - 5+ years of software development experience
            - Strong knowledge of Java, Spring Boot, and PostgreSQL
            - Hands-on experience with Docker, Git, and REST APIs
            - Nice to have: AWS and Kubernetes
            """;

        JobMatchAnalysisResultDto result = matchingService.matchResumeWithDescription(
                7L, "Senior Java Backend Engineer", "FinTech Global", rawJd
        );

        assertThat(result).isNotNull();
        assertThat(result.jobTitle()).isEqualTo("Senior Java Backend Engineer");
        assertThat(result.overallMatchScore()).isGreaterThan(50);
        assertThat(result.matchingSkills()).contains("Java", "Spring Boot", "PostgreSQL");
        assertThat(result.requirements()).isNotEmpty();
        assertThat(result.scoreCalculationExplanation()).contains("CareerIQ Match Formula");
    }

    @Test
    @DisplayName("Issue 3: matchResumeWithJob handles null/short description gracefully without NPE")
    void issue3_matchResumeWithJob_nullDescHandled() {
        Job job = new Job("Java Developer", "Startup Inc", null, "Java, Spring Boot", "PostgreSQL", "Remote", "Full-time", "Mid", "$120k", "https://startup.io/apply");
        job.setId(222L);
        job.setDescription(null); // Explicit null description

        when(resumeRepository.findByIdAndUserId(7L, 42L)).thenReturn(Optional.of(testResume));
        when(jobRepository.findAccessibleJobById(222L, 42L)).thenReturn(Optional.of(job));
        when(matchAnalysisRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        JobMatchAnalysisResultDto result = matchingService.matchResumeWithJob(7L, 222L);

        assertThat(result).isNotNull();
        assertThat(result.overallMatchScore()).isGreaterThan(0);
        assertThat(result.matchingSkills()).contains("Java", "Spring Boot");
    }

    @SuppressWarnings("unchecked")
    private List<JobPosting> invokeEnrichWithUserState(List<JobPosting> jobs, User user) {
        try {
            var method = JobProviderRegistry.class.getDeclaredMethod("enrichWithUserState", List.class, User.class);
            method.setAccessible(true);
            return (List<JobPosting>) method.invoke(providerRegistry, jobs, user);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
