package com.careeriq.resume.intelligence.service;

import com.careeriq.ai.config.AiProperties;
import com.careeriq.ai.service.AiService;
import com.careeriq.job.repository.JobRepository;
import com.careeriq.resume.entity.ExtractionStatus;
import com.careeriq.resume.entity.Resume;
import com.careeriq.resume.intelligence.dto.*;
import com.careeriq.resume.intelligence.entity.ResumeAnalysis;
import com.careeriq.resume.intelligence.entity.ResumeOptimization;
import com.careeriq.resume.intelligence.repository.ResumeAnalysisRepository;
import com.careeriq.resume.intelligence.repository.ResumeOptimizationRepository;
import com.careeriq.resume.repository.ResumeRepository;
import com.careeriq.security.AuthService;
import com.careeriq.user.User;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ResumeIntelligenceServiceTest {

    @Mock
    private ResumeRepository resumeRepository;
    @Mock
    private JobRepository jobRepository;
    @Mock
    private ResumeAnalysisRepository analysisRepository;
    @Mock
    private ResumeOptimizationRepository optimizationRepository;
    @Mock
    private AiService aiService;
    @Mock
    private AuthService authService;

    private ResumeExtractionService extractionService;
    private ResumeKeywordService keywordService;
    private ResumeScoringService scoringService;
    private ResumeEvidenceService evidenceService;
    private AiProperties aiProperties;
    private ObjectMapper objectMapper;

    private ResumeIntelligenceService intelligenceService;
    private User testUser;
    private Resume testResume;

    @BeforeEach
    void setUp() {
        extractionService = new ResumeExtractionService();
        keywordService = new ResumeKeywordService();
        scoringService = new ResumeScoringService();
        evidenceService = new ResumeEvidenceService();
        aiProperties = new AiProperties();
        objectMapper = new ObjectMapper();

        intelligenceService = new ResumeIntelligenceService(
                resumeRepository,
                jobRepository,
                analysisRepository,
                optimizationRepository,
                extractionService,
                keywordService,
                scoringService,
                evidenceService,
                aiService,
                aiProperties,
                authService,
                objectMapper
        );

        testUser = new User();
        testUser.setId(100L);
        testUser.setEmail("alex@example.com");

        testResume = new Resume(
                "Senior Backend",
                "Alex",
                "alex@example.com",
                "555-0100",
                "Backend Engineer",
                "Summary",
                "Java, Spring Boot, PostgreSQL, Docker",
                5,
                "B.S. in Computer Science"
        );
        testResume.setId(1L);
        testResume.setUser(testUser);
        testResume.setExtractionStatus(ExtractionStatus.COMPLETED);
        testResume.setExtractedText("Alex\nalex@example.com\nExperience\n• Built backend microservices using Java 21, Spring Boot 3, and PostgreSQL.\nEducation\nBachelor of Science in Computer Science.");
    }

    @Test
    @DisplayName("analyzeResume should calculate ATS scores and persist analysis")
    void analyzeResume_calculatesScoresAndSaves() {
        when(authService.getRequiredCurrentUserEntity()).thenReturn(testUser);
        when(resumeRepository.findByIdAndUserId(1L, 100L)).thenReturn(Optional.of(testResume));
        when(analysisRepository.save(any(ResumeAnalysis.class))).thenAnswer(invocation -> {
            ResumeAnalysis a = invocation.getArgument(0);
            a.setId(99L);
            return a;
        });
        when(optimizationRepository.save(any(ResumeOptimization.class))).thenAnswer(invocation -> {
            ResumeOptimization o = invocation.getArgument(0);
            o.setId(10L);
            return o;
        });

        ResumeAnalysisRequest request = new ResumeAnalysisRequest("GENERAL", "Backend Engineer", null, null);
        ResumeAnalysisResponse response = intelligenceService.analyzeResume(1L, request);

        assertThat(response.id()).isEqualTo(99L);
        assertThat(response.overallAtsScore()).isGreaterThan(0);
        assertThat(response.atsBreakdown().dimensions()).hasSize(6);
        verify(analysisRepository).save(any(ResumeAnalysis.class));
    }

    @Test
    @DisplayName("acceptOptimization should transition status to ACCEPTED")
    void acceptOptimization_updatesStatus() {
        when(authService.getRequiredCurrentUserEntity()).thenReturn(testUser);

        ResumeOptimization opt = new ResumeOptimization();
        opt.setId(5L);
        opt.setResume(testResume);
        opt.setUser(testUser);
        opt.setSectionName("EXPERIENCE");
        opt.setOriginalText("Built APIs");
        opt.setSuggestedText("Architected high-throughput REST APIs");
        opt.setStatus("PENDING");

        when(optimizationRepository.findByIdAndUserId(5L, 100L)).thenReturn(Optional.of(opt));
        when(optimizationRepository.save(any(ResumeOptimization.class))).thenAnswer(inv -> inv.getArgument(0));

        OptimizationSuggestionDto result = intelligenceService.acceptOptimization(1L, 5L);

        assertThat(result.status()).isEqualTo("ACCEPTED");
        verify(optimizationRepository).save(opt);
    }
}
