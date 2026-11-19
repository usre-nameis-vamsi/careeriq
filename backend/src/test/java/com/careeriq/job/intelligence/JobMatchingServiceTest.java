package com.careeriq.job.intelligence;

import com.careeriq.job.entity.Job;
import com.careeriq.job.entity.JobMatchAnalysis;
import com.careeriq.job.repository.JobMatchAnalysisRepository;
import com.careeriq.job.repository.JobRepository;
import com.careeriq.resume.entity.Resume;
import com.careeriq.resume.repository.ResumeRepository;
import com.careeriq.security.AuthService;
import com.careeriq.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

class JobMatchingServiceTest {

    private ResumeRepository resumeRepository;
    private JobRepository jobRepository;
    private JobMatchAnalysisRepository matchAnalysisRepository;
    private JobDescriptionParserService parserService;
    private JobSkillTaxonomyService taxonomyService;
    private AuthService authService;
    private JobMatchingService matchingService;

    private User testUser;
    private Resume testResume;

    @BeforeEach
    void setUp() {
        resumeRepository = Mockito.mock(ResumeRepository.class);
        jobRepository = Mockito.mock(JobRepository.class);
        matchAnalysisRepository = Mockito.mock(JobMatchAnalysisRepository.class);
        parserService = Mockito.mock(JobDescriptionParserService.class);
        taxonomyService = new JobSkillTaxonomyService();
        authService = Mockito.mock(AuthService.class);

        matchingService = new JobMatchingService(
                resumeRepository, jobRepository, matchAnalysisRepository,
                parserService, taxonomyService, authService
        );

        testUser = new User();
        testUser.setId(10L);
        testUser.setEmail("developer@example.com");

        testResume = new Resume();
        testResume.setId(50L);
        testResume.setUser(testUser);
        testResume.setCandidateName("Alex Developer");
        testResume.setTargetRole("Senior Java Backend Engineer");
        testResume.setExperienceYears(4);
        testResume.setSkills("Java, Spring Boot, PostgreSQL, Docker, REST APIs");
        testResume.setEducation("Bachelor of Science in Computer Science");
        testResume.setExtractedText("Experienced Senior Java Backend Engineer with 4 years building scalable services using Spring Boot and PostgreSQL.");

        when(authService.getRequiredCurrentUserEntity()).thenReturn(testUser);
        when(resumeRepository.findByIdAndUserId(eq(50L), eq(10L))).thenReturn(Optional.of(testResume));
        when(matchAnalysisRepository.save(any(JobMatchAnalysis.class))).thenAnswer(inv -> {
            JobMatchAnalysis a = inv.getArgument(0);
            a.setId(999L);
            return a;
        });
    }

    @Test
    @DisplayName("matchResumeWithJob should compute explainable dimensional score and flag missing skills as NOT_FOUND_IN_RESUME")
    void matchResumeWithJob_computesScoreAndFlagsMissingSkills() {
        Job job = new Job("Senior Java Engineer", "FinTech Corp", "Build banking microservices", "Java, Spring Boot", "Kafka", "Remote", "Full-time", "Senior", "$140k", "https://fintech.com");
        job.setId(200L);

        when(jobRepository.findAccessibleJobById(eq(200L), eq(10L))).thenReturn(Optional.of(job));

        ParsedJobDescriptionDto mockParsed = new ParsedJobDescriptionDto(
                "Senior Java Engineer",
                "FinTech Corp",
                "Remote",
                "REMOTE",
                "Full-time",
                3,
                5,
                List.of("Java", "Spring Boot", "Apache Kafka"), // Apache Kafka missing
                List.of("Kubernetes"),
                List.of("Develop secure payment services"),
                "Bachelor's degree in Computer Science",
                List.of(),
                List.of("Git", "Docker"),
                List.of("Distributed Systems"),
                true
        );

        when(parserService.parseJobDescription(any(), any(), any())).thenReturn(mockParsed);

        JobMatchAnalysisResultDto result = matchingService.matchResumeWithJob(50L, 200L);

        assertThat(result).isNotNull();
        assertThat(result.resumeId()).isEqualTo(50L);
        assertThat(result.jobId()).isEqualTo(200L);
        assertThat(result.overallMatchScore()).isGreaterThan(0).isLessThanOrEqualTo(100);

        // Verify Critical Accuracy Rule: Missing skill must be NOT_FOUND_IN_RESUME, NOT declared unqualified
        RequirementMatchDetailDto kafkaDetail = result.requirements().stream()
                .filter(r -> "Apache Kafka".equals(r.requirement()))
                .findFirst()
                .orElse(null);

        assertThat(kafkaDetail).isNotNull();
        assertThat(kafkaDetail.matchStatus()).isEqualTo("NOT_FOUND_IN_RESUME");
        assertThat(kafkaDetail.supportingEvidence()).isEqualTo("Not cited in resume");
        assertThat(kafkaDetail.explanation()).contains("not detected in the extracted resume text");

        // Verify Matched skill has supporting evidence snippet
        RequirementMatchDetailDto javaDetail = result.requirements().stream()
                .filter(r -> "Java".equals(r.requirement()))
                .findFirst()
                .orElse(null);

        assertThat(javaDetail).isNotNull();
        assertThat(javaDetail.matchStatus()).isEqualTo("MATCHED");
        assertThat(javaDetail.supportingEvidence()).contains("Java");

        // Verify Formula explanation string
        assertThat(result.scoreCalculationExplanation()).contains("CareerIQ Match Formula:");
    }
}
