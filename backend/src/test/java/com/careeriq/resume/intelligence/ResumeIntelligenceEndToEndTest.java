package com.careeriq.resume.intelligence;

import com.careeriq.ai.config.AiProperties;
import com.careeriq.ai.dto.AiResponse;
import com.careeriq.ai.service.AiService;
import com.careeriq.job.repository.JobRepository;
import com.careeriq.resume.entity.ExtractionStatus;
import com.careeriq.resume.entity.Resume;
import com.careeriq.resume.intelligence.dto.ResumeAnalysisRequest;
import com.careeriq.resume.intelligence.dto.ResumeAnalysisResponse;
import com.careeriq.resume.intelligence.dto.ResumeIntelligenceSummaryDto;
import com.careeriq.resume.intelligence.entity.ResumeAnalysis;
import com.careeriq.resume.intelligence.entity.ResumeOptimization;
import com.careeriq.resume.intelligence.repository.ResumeAnalysisRepository;
import com.careeriq.resume.intelligence.repository.ResumeOptimizationRepository;
import com.careeriq.resume.intelligence.service.*;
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

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ResumeIntelligenceEndToEndTest {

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
    private Resume realPdfExtractedResume;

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
        testUser.setId(10L);
        testUser.setEmail("alex.mercer@example.com");

        // Realistic PDF text extraction with percentages, metrics, and special characters
        String extractedPdfText = """
                Alex Mercer
                alex.mercer@example.com | (555) 234-5678 | San Francisco, CA
                linkedin.com/in/alexmercer | github.com/alexmercer

                SUMMARY
                Results-driven Senior Java Backend Engineer with 6+ years of experience architecting high-throughput distributed microservices, REST APIs, and database solutions using Spring Boot, PostgreSQL, and AWS.

                TECHNICAL SKILLS
                Languages: Java 21, TypeScript, Python, SQL, Bash
                Frameworks: Spring Boot, Spring Data JPA, Hibernate, Angular 21, RxJS
                Databases & Cache: PostgreSQL 16, Redis, Kafka
                Cloud & DevOps: AWS, Docker, Kubernetes, Linux, Git, Maven, CI/CD
                Testing: JUnit 5, Mockito, Vitest

                EXPERIENCE
                Senior Software Engineer | CloudTech Solutions
                2021 — Present
                • Architected and deployed 15+ resilient microservices using Java 21 and Spring Boot, handling over 2.5M daily API requests.
                • Optimized complex PostgreSQL queries and indexing schemes, reducing p99 latency by 35% and database CPU utilization by 20%.
                • Integrated Apache Kafka event streams for asynchronous transaction processing across payment services.
                • Mentored 4 junior engineers and instituted automated CI/CD pipelines with GitHub Actions.

                Software Engineer | DataFlow Systems
                2018 — 2021
                • Developed scalable RESTful backend services using Spring MVC, Hibernate, and MySQL.
                • Designed Redis distributed caching tier, cutting redundant database read queries by 45%.
                • Collaborated with frontend engineers to integrate Angular web applications with secure JWT authentication.

                EDUCATION
                Bachelor of Science in Computer Science
                University of California, Berkeley — 2018

                CERTIFICATIONS
                AWS Certified Solutions Architect — Associate (2023)
                Oracle Certified Professional: Java SE 17 Developer (2022)
                """;

        realPdfExtractedResume = new Resume(
                "Alex Mercer — Senior Java Backend Developer",
                "Alex Mercer",
                "alex.mercer@example.com",
                "(555) 234-5678",
                "Senior Java Backend Developer",
                "Results-driven Senior Java Backend Engineer with 6+ years of experience architecting high-throughput distributed microservices.",
                "Java 21, Spring Boot, PostgreSQL, Docker, AWS, Angular",
                6,
                "Bachelor of Science in Computer Science"
        );
        realPdfExtractedResume.setId(101L);
        realPdfExtractedResume.setUser(testUser);
        realPdfExtractedResume.setFileOriginalName("alex_mercer_resume.pdf");
        realPdfExtractedResume.setExtractionStatus(ExtractionStatus.COMPLETED);
        realPdfExtractedResume.setExtractedText(extractedPdfText);
    }

    @Test
    @DisplayName("analyzeResume should succeed end-to-end with real PDF text and fallback AI")
    void testAnalyzeResumeWithRealPdfText() {
        when(authService.getRequiredCurrentUserEntity()).thenReturn(testUser);
        when(resumeRepository.findByIdAndUserId(101L, 10L)).thenReturn(Optional.of(realPdfExtractedResume));

        when(analysisRepository.save(any(ResumeAnalysis.class))).thenAnswer(inv -> {
            ResumeAnalysis a = inv.getArgument(0);
            a.setId(500L);
            return a;
        });

        when(optimizationRepository.save(any(ResumeOptimization.class))).thenAnswer(inv -> {
            ResumeOptimization o = inv.getArgument(0);
            o.setId(1001L);
            return o;
        });

        ResumeAnalysisRequest request = new ResumeAnalysisRequest("GENERAL", "Senior Java Backend Developer", null, null);
        ResumeAnalysisResponse response = intelligenceService.analyzeResume(101L, request);

        assertThat(response).isNotNull();
        assertThat(response.id()).isEqualTo(500L);
        assertThat(response.overallAtsScore()).isBetween(70, 100);
        assertThat(response.atsBreakdown().dimensions()).hasSize(6);
        assertThat(response.structuredData().technicalSkills().programmingLanguages()).contains("Java");
        assertThat(response.optimizationSuggestions()).isNotEmpty();
    }

    @Test
    @DisplayName("analyzeResume should succeed when Gemini returns JSON rewrites")
    void testAnalyzeResumeWithGeminiResponse() {
        // Configure Gemini
        aiProperties.setApiKey("mock-key-for-test");

        when(authService.getRequiredCurrentUserEntity()).thenReturn(testUser);
        when(resumeRepository.findByIdAndUserId(101L, 10L)).thenReturn(Optional.of(realPdfExtractedResume));

        String geminiJson = """
                [
                  {
                    "sectionName": "EXPERIENCE",
                    "originalText": "Developed scalable RESTful backend services using Spring MVC, Hibernate, and MySQL.",
                    "suggestedText": "Architected high-throughput RESTful services using Spring MVC and Hibernate, reducing query latency by 35% [insert outcome].",
                    "reasonForChange": "Strengthened action verbs and framed with quantifiable latency outcomes.",
                    "keywordsImproved": ["Spring MVC", "Hibernate", "High-Throughput"]
                  }
                ]
                """;

        when(aiService.generate(any())).thenReturn(
                new AiResponse(geminiJson, "google-gemini", "gemini-3.5-flash", 450L)
        );

        when(analysisRepository.save(any(ResumeAnalysis.class))).thenAnswer(inv -> {
            ResumeAnalysis a = inv.getArgument(0);
            a.setId(501L);
            return a;
        });

        when(optimizationRepository.save(any(ResumeOptimization.class))).thenAnswer(inv -> {
            ResumeOptimization o = inv.getArgument(0);
            o.setId(1002L);
            return o;
        });

        ResumeAnalysisRequest request = new ResumeAnalysisRequest("GENERAL", "Senior Java Backend Developer", null, null);
        ResumeAnalysisResponse response = intelligenceService.analyzeResume(101L, request);

        assertThat(response).isNotNull();
        assertThat(response.optimizationSuggestions()).hasSize(1);
        assertThat(response.optimizationSuggestions().get(0).suggestedText()).contains("Engineered");
    }

    @Test
    @DisplayName("getResumeSummary should succeed for real resume")
    void testGetResumeSummary() {
        when(authService.getRequiredCurrentUserEntity()).thenReturn(testUser);
        when(resumeRepository.findByIdAndUserId(101L, 10L)).thenReturn(Optional.of(realPdfExtractedResume));

        ResumeIntelligenceSummaryDto summary = intelligenceService.getResumeSummary(101L);
        assertThat(summary).isNotNull();
        assertThat(summary.resumeId()).isEqualTo(101L);
        assertThat(summary.detectedTopSkills()).contains("Java 21");
    }
}
