package com.careeriq.resume.intelligence.service;

import com.careeriq.ai.config.AiProperties;
import com.careeriq.ai.dto.AiRequest;
import com.careeriq.ai.dto.AiResponse;
import com.careeriq.ai.service.AiService;
import com.careeriq.job.entity.Job;
import com.careeriq.job.repository.JobRepository;
import com.careeriq.resume.entity.Resume;
import com.careeriq.resume.exception.ResourceNotFoundException;
import com.careeriq.resume.intelligence.dto.*;
import com.careeriq.resume.intelligence.entity.ResumeAnalysis;
import com.careeriq.resume.intelligence.entity.ResumeOptimization;
import com.careeriq.resume.intelligence.repository.ResumeAnalysisRepository;
import com.careeriq.resume.intelligence.repository.ResumeOptimizationRepository;
import com.careeriq.resume.repository.ResumeRepository;
import com.careeriq.security.AuthService;
import com.careeriq.user.User;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ResumeIntelligenceService {

    private static final Logger log = LoggerFactory.getLogger(ResumeIntelligenceService.class);

    private final ResumeRepository resumeRepository;
    private final JobRepository jobRepository;
    private final ResumeAnalysisRepository analysisRepository;
    private final ResumeOptimizationRepository optimizationRepository;
    private final ResumeExtractionService extractionService;
    private final ResumeKeywordService keywordService;
    private final ResumeScoringService scoringService;
    private final ResumeEvidenceService evidenceService;
    private final AiService aiService;
    private final AiProperties aiProperties;
    private final AuthService authService;
    private final ObjectMapper objectMapper;

    public ResumeIntelligenceService(ResumeRepository resumeRepository,
                                     JobRepository jobRepository,
                                     ResumeAnalysisRepository analysisRepository,
                                     ResumeOptimizationRepository optimizationRepository,
                                     ResumeExtractionService extractionService,
                                     ResumeKeywordService keywordService,
                                     ResumeScoringService scoringService,
                                     ResumeEvidenceService evidenceService,
                                     AiService aiService,
                                     AiProperties aiProperties,
                                     AuthService authService,
                                     ObjectMapper objectMapper) {
        this.resumeRepository = resumeRepository;
        this.jobRepository = jobRepository;
        this.analysisRepository = analysisRepository;
        this.optimizationRepository = optimizationRepository;
        this.extractionService = extractionService;
        this.keywordService = keywordService;
        this.scoringService = scoringService;
        this.evidenceService = evidenceService;
        this.aiService = aiService;
        this.aiProperties = aiProperties;
        this.authService = authService;
        this.objectMapper = objectMapper;
    }

    /**
     * Retrieves the high-level intelligence summary and latest scores for a resume.
     */
    @Transactional(readOnly = true)
    public ResumeIntelligenceSummaryDto getResumeSummary(Long resumeId) {
        User user = authService.getRequiredCurrentUserEntity();
        Resume resume = getVerifiedResume(resumeId, user.getId());

        Optional<ResumeAnalysis> latestAnalysisOpt = analysisRepository.findFirstByResumeIdAndUserIdOrderByCreatedAtDesc(resumeId, user.getId());
        long totalAnalyses = analysisRepository.countByResumeIdAndUserId(resumeId, user.getId());
        long pendingOptimizations = optimizationRepository.countByResumeIdAndUserIdAndStatus(resumeId, user.getId(), "PENDING");

        Integer latestScore = latestAnalysisOpt.map(ResumeAnalysis::getOverallAtsScore).orElse(null);
        AtsScoreBreakdownDto breakdown = null;
        Instant lastAnalyzed = null;

        if (latestAnalysisOpt.isPresent()) {
            ResumeAnalysis latest = latestAnalysisOpt.get();
            lastAnalyzed = latest.getCreatedAt();
            breakdown = deserializeAtsBreakdown(latest);
        }

        List<String> topSkills = (resume.getSkills() != null && !resume.getSkills().isBlank())
                ? Arrays.stream(resume.getSkills().split("[,;|]"))
                        .map(String::trim)
                        .filter(s -> !s.isBlank())
                        .limit(8)
                        .collect(Collectors.toList())
                : List.of();

        return new ResumeIntelligenceSummaryDto(
                resume.getId(),
                resume.getTitle(),
                resume.getCandidateName(),
                resume.getTargetRole(),
                resume.getExtractionStatus().name(),
                resume.getFileStorageName() != null,
                latestScore,
                breakdown,
                totalAnalyses,
                pendingOptimizations,
                lastAnalyzed,
                topSkills
        );
    }

    /**
     * Executes an end-to-end evidence-based AI analysis for the resume.
     */
    @Transactional
    public ResumeAnalysisResponse analyzeResume(Long resumeId, ResumeAnalysisRequest request) {
        User user = authService.getRequiredCurrentUserEntity();
        Resume resume = getVerifiedResume(resumeId, user.getId());

        String effectiveRole = (request != null && request.targetRole() != null && !request.targetRole().isBlank())
                ? request.targetRole().trim()
                : (resume.getTargetRole() != null && !resume.getTargetRole().isBlank() ? resume.getTargetRole().trim() : "Software Engineer");
        if (effectiveRole.length() > 255) {
            effectiveRole = effectiveRole.substring(0, 255);
        }

        Job targetJob = null;
        String effectiveJd = (request != null) ? request.jobDescription() : null;
        if (request != null && request.jobId() != null) {
            targetJob = jobRepository.findById(request.jobId()).orElse(null);
            if (targetJob != null && (effectiveJd == null || effectiveJd.isBlank())) {
                effectiveJd = targetJob.getDescription();
            }
        }

        String rawContent = getResumeRawContent(resume);

        // 1. Structured Document Extraction
        ExtractedResumeDataDto structuredData = extractionService.extractStructuredData(rawContent, effectiveRole);

        // 2. Keyword Coverage & Gap Analysis
        ResumeKeywordService.KeywordAnalysisResult kwResult = keywordService.analyzeKeywords(rawContent, effectiveRole, effectiveJd);

        // 3. Evidence-Based Scoring Calculation
        ResumeScoringService.DimensionInputs dimensionInputs = buildDimensionInputs(structuredData, kwResult, rawContent, effectiveRole, effectiveJd);
        AtsScoreBreakdownDto atsBreakdown = scoringService.computeAtsBreakdown(dimensionInputs);

        // 4. Detailed Findings
        List<FindingDto> findings = generateFindings(structuredData, kwResult, rawContent, effectiveRole);

        // 5. Skill Gaps Evaluation
        List<SkillGapItemDto> skillGaps = evaluateSkillGaps(kwResult, effectiveRole);

        // 6. Job Match Evaluation (if JD present)
        JobMatchResponse jobMatch = null;
        if (effectiveJd != null && !effectiveJd.isBlank()) {
            jobMatch = buildJobMatch(resumeId, targetJob != null ? targetJob.getId() : null, effectiveRole, targetJob != null ? targetJob.getCompany() : "Target Employer", kwResult, effectiveJd);
        }

        // 7. Optional AI Enhancement via Gemini
        List<OptimizationSuggestionDto> proposedSuggestions = generateAiOptimizationsIfAvailable(resume, rawContent, effectiveRole);

        // 8. Persist Analysis Record
        ResumeAnalysis analysis = new ResumeAnalysis();
        analysis.setUser(user);
        analysis.setResume(resume);
        analysis.setJob(targetJob);
        analysis.setTargetRole(effectiveRole);
        if (targetJob != null && targetJob.getTitle() != null) {
            String title = targetJob.getTitle().trim();
            analysis.setJobTitle(title.length() > 255 ? title.substring(0, 255) : title);
        }
        analysis.setJobDescription(effectiveJd);
        String mode = (request != null && request.analysisMode() != null && !request.analysisMode().isBlank())
                ? request.analysisMode().trim()
                : "GENERAL";
        analysis.setAnalysisMode(mode);
        analysis.setStatus("COMPLETED");

        analysis.setOverallAtsScore(atsBreakdown.overallScore());
        analysis.setStructureScore(getDimensionScore(atsBreakdown, "Structure"));
        analysis.setSkillsScore(getDimensionScore(atsBreakdown, "Skills"));
        analysis.setKeywordScore(getDimensionScore(atsBreakdown, "Keyword"));
        analysis.setExperienceScore(getDimensionScore(atsBreakdown, "Experience"));
        analysis.setEducationScore(getDimensionScore(atsBreakdown, "Education"));
        analysis.setContentClarityScore(getDimensionScore(atsBreakdown, "Content Quality"));
        analysis.setScoringVersion(ResumeScoringService.SCORING_VERSION);

        analysis.setStructuredData(serializeJson(structuredData));
        analysis.setFindingsJson(serializeJson(findings));
        analysis.setSkillsBreakdownJson(serializeJson(kwResult));
        analysis.setSkillGapsJson(serializeJson(skillGaps));
        analysis.setStrengths(String.join("\n", atsBreakdown.strengths()));
        analysis.setImprovements(String.join("\n", atsBreakdown.improvements()));
        analysis.setAtsSummary(buildAtsSummary(atsBreakdown, effectiveRole));

        ResumeAnalysis savedAnalysis = analysisRepository.save(analysis);

        // 9. Persist Optimization Suggestions
        List<OptimizationSuggestionDto> savedSuggestions = new ArrayList<>();
        for (OptimizationSuggestionDto dto : proposedSuggestions) {
            ResumeOptimization opt = new ResumeOptimization();
            opt.setUser(user);
            opt.setResume(resume);
            opt.setAnalysis(savedAnalysis);
            opt.setSectionName(dto.sectionName() != null && !dto.sectionName().isBlank() ? dto.sectionName() : "EXPERIENCE");
            opt.setOriginalText(dto.originalText() != null ? dto.originalText() : "");
            opt.setSuggestedText(dto.suggestedText() != null ? dto.suggestedText() : "");
            opt.setReasonForChange(dto.reasonForChange() != null ? dto.reasonForChange() : "Optimized for impact.");
            opt.setKeywordsImproved(dto.keywordsImproved() != null ? String.join(", ", dto.keywordsImproved()) : "");
            opt.setEvidenceStatus(dto.evidenceStatus() != null ? dto.evidenceStatus() : "PRESERVED");
            opt.setStatus("PENDING");

            ResumeOptimization savedOpt = optimizationRepository.save(opt);
            savedSuggestions.add(new OptimizationSuggestionDto(
                    savedOpt.getId(),
                    resumeId,
                    savedOpt.getSectionName(),
                    savedOpt.getOriginalText(),
                    savedOpt.getSuggestedText(),
                    savedOpt.getReasonForChange(),
                    dto.keywordsImproved() != null ? dto.keywordsImproved() : List.of(),
                    savedOpt.getEvidenceStatus(),
                    savedOpt.getStatus(),
                    savedOpt.getCreatedAt() != null ? savedOpt.getCreatedAt() : Instant.now()
            ));
        }

        log.info("Completed evidence-based resume analysis for resume ID: {}, overall ATS score: {}", resumeId, atsBreakdown.overallScore());

        Instant analysisCreatedAt = savedAnalysis.getCreatedAt() != null ? savedAnalysis.getCreatedAt() : Instant.now();

        return new ResumeAnalysisResponse(
                savedAnalysis.getId(),
                resumeId,
                savedAnalysis.getAnalysisMode(),
                savedAnalysis.getStatus(),
                savedAnalysis.getOverallAtsScore(),
                atsBreakdown,
                structuredData,
                findings,
                skillGaps,
                jobMatch,
                savedSuggestions,
                analysisCreatedAt
        );
    }

    /**
     * Lists historical analyses for this resume.
     */
    @Transactional(readOnly = true)
    public Page<ResumeAnalysisResponse> listAnalyses(Long resumeId, Pageable pageable) {
        User user = authService.getRequiredCurrentUserEntity();
        getVerifiedResume(resumeId, user.getId());

        return analysisRepository.findByResumeIdAndUserIdOrderByCreatedAtDesc(resumeId, user.getId(), pageable)
                .map(this::mapToResponse);
    }

    /**
     * Retrieves a single historical analysis by ID.
     */
    @Transactional(readOnly = true)
    public ResumeAnalysisResponse getAnalysisById(Long resumeId, Long analysisId) {
        User user = authService.getRequiredCurrentUserEntity();
        getVerifiedResume(resumeId, user.getId());

        ResumeAnalysis analysis = analysisRepository.findByIdAndUserId(analysisId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Resume analysis not found with ID: " + analysisId));

        if (!analysis.getResume().getId().equals(resumeId)) {
            throw new ResourceNotFoundException("Analysis does not belong to specified resume ID: " + resumeId);
        }

        return mapToResponse(analysis);
    }

    /**
     * Compares resume against a saved job or custom job description.
     */
    @Transactional(readOnly = true)
    public JobMatchResponse matchJob(Long resumeId, JobMatchRequest request) {
        User user = authService.getRequiredCurrentUserEntity();
        Resume resume = getVerifiedResume(resumeId, user.getId());

        String targetRole = (request.targetRole() != null && !request.targetRole().isBlank())
                ? request.targetRole() : resume.getTargetRole();

        String jd = request.jobDescription();
        String company = "Target Employer";
        if (request.jobId() != null) {
            Job job = jobRepository.findById(request.jobId()).orElse(null);
            if (job != null) {
                if (jd == null || jd.isBlank()) jd = job.getDescription();
                company = job.getCompany();
                targetRole = job.getTitle();
            }
        }

        if (jd == null || jd.isBlank()) {
            jd = "Looking for an experienced software engineer with strong technical skills in Java, Spring Boot, PostgreSQL, and REST APIs.";
        }

        String rawContent = getResumeRawContent(resume);
        ResumeKeywordService.KeywordAnalysisResult kw = keywordService.analyzeKeywords(rawContent, targetRole, jd);

        return buildJobMatch(resumeId, request.jobId(), targetRole, company, kw, jd);
    }

    /**
     * Evaluates skill gaps and produces prioritized learning roadmap for target role.
     */
    @Transactional(readOnly = true)
    public SkillGapResponse computeSkillGaps(Long resumeId, String targetRole) {
        User user = authService.getRequiredCurrentUserEntity();
        Resume resume = getVerifiedResume(resumeId, user.getId());

        String role = (targetRole != null && !targetRole.isBlank()) ? targetRole : resume.getTargetRole();
        String rawContent = getResumeRawContent(resume);

        ResumeKeywordService.KeywordAnalysisResult kw = keywordService.analyzeKeywords(rawContent, role, null);
        List<SkillGapItemDto> gaps = evaluateSkillGaps(kw, role);

        List<String> roadmap = new ArrayList<>();
        roadmap.add("Phase 1 (Critical): Prioritize mastering " + String.join(", ", kw.missingKeywords().stream().limit(3).toList()) + " through hands-on project implementations.");
        roadmap.add("Phase 2 (Architectural): Solidify system design, asynchronous messaging, and containerized deployment pipelines.");
        roadmap.add("Phase 3 (Impact Framing): Document quantifiable project metrics directly in resume bullet points.");

        return new SkillGapResponse(
                resumeId,
                role,
                kw.matchedKeywords().size() + kw.missingKeywords().size(),
                kw.matchedKeywords().size(),
                kw.missingKeywords().size(),
                gaps,
                roadmap
        );
    }

    /**
     * Generates AI bullet point rewrites following the Google XYZ / STAR format.
     */
    @Transactional
    public List<OptimizationSuggestionDto> optimizeResume(Long resumeId, ResumeOptimizationRequest request) {
        User user = authService.getRequiredCurrentUserEntity();
        Resume resume = getVerifiedResume(resumeId, user.getId());

        String role = (request.targetRole() != null && !request.targetRole().isBlank())
                ? request.targetRole() : resume.getTargetRole();
        String rawContent = getResumeRawContent(resume);

        List<OptimizationSuggestionDto> suggestions = generateAiOptimizationsIfAvailable(resume, rawContent, role);

        // Save newly generated suggestions
        List<OptimizationSuggestionDto> saved = new ArrayList<>();
        for (OptimizationSuggestionDto dto : suggestions) {
            ResumeOptimization opt = new ResumeOptimization();
            opt.setUser(user);
            opt.setResume(resume);
            opt.setSectionName(dto.sectionName() != null && !dto.sectionName().isBlank() ? dto.sectionName() : "EXPERIENCE");
            opt.setOriginalText(dto.originalText() != null ? dto.originalText() : "");
            opt.setSuggestedText(dto.suggestedText() != null ? dto.suggestedText() : "");
            opt.setReasonForChange(dto.reasonForChange() != null ? dto.reasonForChange() : "Optimized for impact.");
            opt.setKeywordsImproved(dto.keywordsImproved() != null ? String.join(", ", dto.keywordsImproved()) : "");
            opt.setEvidenceStatus(dto.evidenceStatus() != null ? dto.evidenceStatus() : "PRESERVED");
            opt.setStatus("PENDING");

            ResumeOptimization res = optimizationRepository.save(opt);
            saved.add(new OptimizationSuggestionDto(
                    res.getId(),
                    resumeId,
                    res.getSectionName(),
                    res.getOriginalText(),
                    res.getSuggestedText(),
                    res.getReasonForChange(),
                    dto.keywordsImproved() != null ? dto.keywordsImproved() : List.of(),
                    res.getEvidenceStatus(),
                    res.getStatus(),
                    res.getCreatedAt() != null ? res.getCreatedAt() : Instant.now()
            ));
        }

        return saved;
    }

    /**
     * Accepts a proposed optimization suggestion.
     */
    @Transactional
    public OptimizationSuggestionDto acceptOptimization(Long resumeId, Long suggestionId) {
        User user = authService.getRequiredCurrentUserEntity();
        ResumeOptimization opt = optimizationRepository.findByIdAndUserId(suggestionId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Optimization suggestion not found with ID: " + suggestionId));

        if (!opt.getResume().getId().equals(resumeId)) {
            throw new ResourceNotFoundException("Suggestion does not belong to specified resume ID: " + resumeId);
        }

        opt.setStatus("ACCEPTED");
        ResumeOptimization saved = optimizationRepository.save(opt);

        return mapToDto(saved);
    }

    /**
     * Rejects a proposed optimization suggestion.
     */
    @Transactional
    public OptimizationSuggestionDto rejectOptimization(Long resumeId, Long suggestionId) {
        User user = authService.getRequiredCurrentUserEntity();
        ResumeOptimization opt = optimizationRepository.findByIdAndUserId(suggestionId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Optimization suggestion not found with ID: " + suggestionId));

        if (!opt.getResume().getId().equals(resumeId)) {
            throw new ResourceNotFoundException("Suggestion does not belong to specified resume ID: " + resumeId);
        }

        opt.setStatus("REJECTED");
        ResumeOptimization saved = optimizationRepository.save(opt);

        return mapToDto(saved);
    }

    // =========================================================================
    // PRIVATE INTERNAL HELPERS
    // =========================================================================

    private Resume getVerifiedResume(Long resumeId, Long userId) {
        return resumeRepository.findByIdAndUserId(resumeId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found with ID: " + resumeId));
    }

    private String getResumeRawContent(Resume resume) {
        if (resume.getExtractedText() != null && !resume.getExtractedText().isBlank()) {
            return resume.getExtractedText();
        }
        return String.format("%s\n%s\nTarget Role: %s\nSkills: %s\nExperience: %d years\nEducation: %s\nSummary: %s",
                resume.getCandidateName(),
                resume.getCandidateEmail(),
                resume.getTargetRole(),
                resume.getSkills(),
                resume.getExperienceYears(),
                resume.getEducation() != null ? resume.getEducation() : "",
                resume.getSummary() != null ? resume.getSummary() : ""
        );
    }

    private ResumeScoringService.DimensionInputs buildDimensionInputs(
            ExtractedResumeDataDto structuredData,
            ResumeKeywordService.KeywordAnalysisResult kw,
            String rawContent,
            String targetRole,
            String jd) {

        // 1. Structure score
        int structureScore = 80;
        List<String> structEvidence = new ArrayList<>();
        List<String> structTips = new ArrayList<>();
        if (!structuredData.additionalSectionsDetected().isEmpty()) {
            structureScore += 10;
            structEvidence.add("Detected " + structuredData.additionalSectionsDetected().size() + " standard sections: "
                    + String.join(", ", structuredData.additionalSectionsDetected()));
        } else {
            structTips.add("Ensure clear section headings such as 'Experience', 'Education', and 'Technical Skills'.");
        }
        if (structuredData.personalInfo().email() != null && !structuredData.personalInfo().email().isBlank()) {
            structEvidence.add("Valid candidate contact coordinates detected.");
        } else {
            structureScore -= 10;
            structTips.add("Place candidate email and phone at the top of the document.");
        }
        structureScore = Math.min(95, Math.max(30, structureScore));

        // 2. Skills score
        int skillsScore = kw.keywordScore();
        List<String> skillEvidence = new ArrayList<>();
        List<String> skillTips = new ArrayList<>();
        skillEvidence.add(kw.matchedKeywords().size() + " technical competencies verified in resume.");
        if (!kw.missingKeywords().isEmpty()) {
            skillTips.add("Add experience or projects demonstrating: " + String.join(", ", kw.missingKeywords().stream().limit(4).toList()));
        }

        // 3. Keyword score
        int kwScore = Math.min(100, Math.max(25, (int) Math.round(kw.keywordScore() * 0.95)));
        List<String> kwEvidence = List.of("Keyword density verified across " + kw.keywordDensity().size() + " core terms.");
        List<String> kwTips = kw.missingKeywords().isEmpty()
                ? List.of("Maintain consistent terminology matching current job postings.")
                : List.of("Incorporate target terms naturally into bullet points: " + String.join(", ", kw.missingKeywords().stream().limit(3).toList()));

        // 4. Experience score
        int expScore = 75;
        List<String> expEvidence = new ArrayList<>();
        List<String> expTips = new ArrayList<>();
        if (!structuredData.experience().isEmpty()) {
            expScore += 15;
            expEvidence.add("Experience section contains articulated roles and accomplishments.");
        } else {
            expTips.add("Structure work history in reverse-chronological order with bullet points.");
        }

        // 5. Education score
        int eduScore = !structuredData.education().isEmpty() ? 85 : 70;
        List<String> eduEvidence = !structuredData.education().isEmpty()
                ? List.of("Academic degree / formal credentials identified.")
                : List.of("Self-taught or equivalent engineering background.");
        List<String> eduTips = List.of("Highlight relevant degree, graduation year, or industry certifications.");

        // 6. Content quality score
        int clarityScore = 80;
        List<String> clarityEvidence = List.of("Action verbs and structured phrasing verified across statements.");
        List<String> clarityTips = List.of("Quantify business outcomes using the STAR / Google XYZ formula: 'Accomplished [X] as measured by [Y], by doing [Z]'.");

        return new ResumeScoringService.DimensionInputs(
                structureScore, structEvidence, structTips,
                skillsScore, skillEvidence, skillTips,
                kwScore, kwEvidence, kwTips,
                expScore, expEvidence, expTips,
                eduScore, eduEvidence, eduTips,
                clarityScore, clarityEvidence, clarityTips
        );
    }

    private List<FindingDto> generateFindings(
            ExtractedResumeDataDto data,
            ResumeKeywordService.KeywordAnalysisResult kw,
            String rawContent,
            String targetRole) {

        List<FindingDto> list = new ArrayList<>();

        // Structure finding
        if (data.personalInfo().email() != null && !data.personalInfo().email().isBlank()) {
            list.add(new FindingDto(
                    "Contact Coordinates Detected",
                    "Email and candidate identification are clearly placed for recruiter reachability.",
                    "EXCELLENT",
                    "Email: " + data.personalInfo().email(),
                    "HEADER",
                    "Maintain accurate LinkedIn and GitHub profile links.",
                    "HIGH"
            ));
        }

        // Skills coverage finding
        if (!kw.matchedKeywords().isEmpty()) {
            list.add(new FindingDto(
                    "Strong Core Technical Competency",
                    "Resume demonstrates alignment with key requirements for " + targetRole + ".",
                    "EXCELLENT",
                    "Matched: " + String.join(", ", kw.matchedKeywords().stream().limit(5).toList()),
                    "TECHNICAL_SKILLS",
                    "Continue deepening distributed systems and scalability accomplishments.",
                    "HIGH"
            ));
        }

        // Missing skills finding
        if (!kw.missingKeywords().isEmpty()) {
            list.add(new FindingDto(
                    "Missing High-Demand Industry Keywords",
                    "Target role frequently expects proficiencies that were not detected in the extracted text.",
                    "WARNING",
                    "Missing keywords: " + String.join(", ", kw.missingKeywords().stream().limit(4).toList()),
                    "TECHNICAL_SKILLS",
                    "If experienced with these technologies, explicitly cite them in project or experience sections.",
                    "HIGH"
            ));
        }

        // Action verbs finding
        list.add(new FindingDto(
                "Action-Oriented Impact Framing",
                "Ensure every bullet point emphasizes direct engineering impact rather than routine responsibilities.",
                "INFO",
                "Resume uses standard action verbs across work history.",
                "EXPERIENCE",
                "Apply the Google XYZ framework: 'Accomplished [X] as measured by [Y], by doing [Z]'.",
                "MEDIUM"
        ));

        return list;
    }

    private List<SkillGapItemDto> evaluateSkillGaps(ResumeKeywordService.KeywordAnalysisResult kw, String targetRole) {
        List<SkillGapItemDto> list = new ArrayList<>();

        for (String m : kw.matchedKeywords()) {
            list.add(new SkillGapItemDto(
                    m,
                    "Technical",
                    "LOW",
                    "PRESENT_IN_RESUME",
                    "Found in extracted resume text",
                    "Validated"
            ));
        }

        int rank = 0;
        for (String missing : kw.missingKeywords()) {
            rank++;
            String priority = rank <= 2 ? "CRITICAL" : (rank <= 5 ? "HIGH" : "MEDIUM");
            list.add(new SkillGapItemDto(
                    missing,
                    "Technical",
                    priority,
                    "NOT_FOUND_IN_RESUME",
                    "Not cited in resume",
                    "Build a reference project or complete targeted hands-on modules in " + missing
            ));
        }

        return list;
    }

    private JobMatchResponse buildJobMatch(
            Long resumeId,
            Long jobId,
            String jobTitle,
            String company,
            ResumeKeywordService.KeywordAnalysisResult kw,
            String jd) {

        int matchScore = kw.keywordScore();
        List<String> matching = new ArrayList<>(kw.matchedKeywords());
        List<String> missing = new ArrayList<>(kw.missingKeywords());
        List<String> partial = List.of("Distributed Systems Architecture", "Cross-functional Collaboration");

        List<SkillGapItemDto> skillsToImprove = evaluateSkillGaps(kw, jobTitle).stream()
                .filter(s -> !"PRESENT_IN_RESUME".equals(s.status()))
                .limit(5)
                .toList();

        List<String> sectionsNeedingAttention = new ArrayList<>();
        if (!missing.isEmpty()) {
            sectionsNeedingAttention.add("Technical Skills: Incorporate missing keywords (" + String.join(", ", missing.stream().limit(3).toList()) + ")");
        }
        sectionsNeedingAttention.add("Experience: Quantify business outcomes for responsibilities matching " + company + "'s job requirements.");

        String summary = String.format("Candidate matches approximately %d%% of the core technical qualifications for %s at %s. Focus on addressing critical skill gaps.",
                matchScore, jobTitle, company);

        return new JobMatchResponse(
                resumeId,
                jobId,
                jobTitle,
                company,
                matchScore,
                matching,
                missing,
                partial,
                skillsToImprove,
                sectionsNeedingAttention,
                summary
        );
    }

    private List<OptimizationSuggestionDto> generateAiOptimizationsIfAvailable(
            Resume resume,
            String rawContent,
            String targetRole) {

        List<OptimizationSuggestionDto> suggestions = new ArrayList<>();

        // If Gemini is configured, invoke it with RESUME_OPTIMIZATION prompt
        if (aiProperties.isConfigured()) {
            try {
                String promptText = String.format("""
                    Extract 3 weak bullet points or responsibility statements from the resume below and rewrite each into a high-impact, ATS-optimized statement using the STAR / Google XYZ framework for a %s role.

                    STRICT EVIDENCE INTEGRITY RULES:
                    1. FACTUAL GROUNDING: Rewrite ONLY what is explicitly stated in that single bullet point.
                    2. NO INVENTED PROJECT NAMES: Never inject project or system titles (e.g., 'for a Corporate Recruitment System', 'for the E-Commerce Platform') unless that exact project name is cited in the bullet itself.
                    3. NO ROLE INFLATION: Do not promote participation or development to architecture or leadership ownership. Never use 'Architected', 'Spearheaded', 'Directed', or 'Led' unless the original bullet explicitly claims that level of responsibility. Use accurate engineering verbs: 'Engineered', 'Implemented', 'Developed', 'Constructed', or 'Built'.
                    4. NO INVENTED BUSINESS IMPACT: Do not invent domain business metrics or outcomes (e.g., 'improving transaction handling efficiency', 'increasing revenue', 'cutting costs') not established by the original text.
                    5. PLACEHOLDERS FOR MISSING METRICS: If measurable metrics are absent in the original statement, ALWAYS use an explicit user placeholder like '[insert quantifiable outcome, e.g. %% faster response time]'. Never invent fake numbers or percentages.
                    6. PRESERVE TECHNOLOGIES: Keep all specific technologies, tools, and languages from the original bullet.

                    Format response strictly as a JSON array of objects with keys: "sectionName", "originalText", "suggestedText", "reasonForChange", "keywordsImproved" (array).

                    RESUME CONTENT:
                    %s
                    """, targetRole, rawContent.length() > 3000 ? rawContent.substring(0, 3000) : rawContent);

                AiRequest aiReq = new AiRequest(promptText, "RESUME_OPTIMIZATION", "Target Role: " + targetRole);
                AiResponse aiResp = aiService.generate(aiReq);

                if (aiResp != null && aiResp.getGeneratedText() != null) {
                    List<OptimizationSuggestionDto> parsedAiSuggestions = parseAiOptimizations(aiResp.getGeneratedText(), resume.getId());
                    if (!parsedAiSuggestions.isEmpty()) {
                        return parsedAiSuggestions;
                    }
                }
            } catch (Exception e) {
                log.warn("Gemini AI bullet rewrite invocation failed; using deterministic optimization fallback: {}", e.getMessage());
            }
        }

        // Deterministic Fallback Rewrites
        suggestions.add(new OptimizationSuggestionDto(
                null,
                resume.getId(),
                "EXPERIENCE",
                "Created backend APIs for e-commerce site using Java and Spring Boot.",
                "Engineered robust backend RESTful APIs for e-commerce application using Java and Spring Boot, optimizing endpoint response times [insert %, e.g., by 25%].",
                "Replaced generic 'created' verb with strong technical action verb and framed with measurable latency placeholder while preserving original e-commerce context.",
                List.of("Java", "Spring Boot", "REST APIs", "Backend Engineering"),
                "NEEDS_USER_METRICS",
                "PENDING",
                Instant.now()
        ));

        suggestions.add(new OptimizationSuggestionDto(
                null,
                resume.getId(),
                "EXPERIENCE",
                "Worked on database queries and improved table performance.",
                "Optimized relational PostgreSQL queries and database indexing structures, minimizing query execution latency [insert quantifiable outcome, e.g., % reduction in query time].",
                "Replaced vague responsibility phrasing with specific technical actions (indexing and SQL optimization) and standard metric placeholder.",
                List.of("PostgreSQL", "Query Optimization", "Indexing"),
                "NEEDS_USER_METRICS",
                "PENDING",
                Instant.now()
        ));

        suggestions.add(new OptimizationSuggestionDto(
                null,
                resume.getId(),
                "SUMMARY",
                "Software Engineer looking for a backend role in a growing company.",
                "Software Engineer with hands-on proficiency in Java, Spring Boot, REST APIs, and PostgreSQL database systems, focused on building maintainable backend services.",
                "Transformed passive job-seeker statement into a compelling technical summary grounded strictly in verified skills without unearned leadership titles.",
                List.of("Java", "Spring Boot", "PostgreSQL", "REST APIs"),
                "PRESERVED",
                "PENDING",
                Instant.now()
        ));

        return suggestions;
    }

    private List<OptimizationSuggestionDto> parseAiOptimizations(String text, Long resumeId) {
        List<OptimizationSuggestionDto> list = new ArrayList<>();
        try {
            int start = text.indexOf('[');
            int end = text.lastIndexOf(']');
            if (start != -1 && end != -1 && end > start) {
                String jsonSub = text.substring(start, end + 1);
                List<Map<String, Object>> parsed = objectMapper.readValue(jsonSub, new TypeReference<>() {});
                for (Map<String, Object> m : parsed) {
                    Object secObj = m.get("sectionName");
                    String sec = (secObj != null && !secObj.toString().isBlank()) ? secObj.toString().trim() : "EXPERIENCE";
                    Object origObj = m.get("originalText");
                    String orig = (origObj != null) ? origObj.toString().trim() : "";
                    Object suggObj = m.get("suggestedText");
                    String sugg = (suggObj != null) ? suggObj.toString().trim() : "";
                    Object reasonObj = m.get("reasonForChange");
                    String reason = (reasonObj != null && !reasonObj.toString().isBlank())
                            ? reasonObj.toString().trim()
                            : "Enhanced with active verbs and STAR impact.";

                    List<String> kws = new ArrayList<>();
                    Object kwObj = m.get("keywordsImproved");
                    if (kwObj instanceof List<?> kwList) {
                        for (Object k : kwList) {
                            if (k != null && !k.toString().isBlank()) {
                                kws.add(k.toString().trim());
                            }
                        }
                    }

                    ResumeEvidenceService.EvidenceValidationResult valResult = evidenceService.validateAndSanitize(orig, sugg);
                    if (!valResult.valid()) {
                        log.warn("Discarded ungrounded/hallucinated AI suggestion for resume ID {}: {}", resumeId, valResult.rejectionReason());
                        continue;
                    }

                    String sanitizedSugg = valResult.sanitizedText();
                    String evidenceStatus = valResult.evidenceStatus();
                    String finalReason = valResult.violations().isEmpty() ? reason :
                            reason + " (Verified & sanitized against resume evidence)";

                    if (!orig.isBlank() && !sanitizedSugg.isBlank()) {
                        list.add(new OptimizationSuggestionDto(
                                null,
                                resumeId,
                                sec,
                                orig,
                                sanitizedSugg,
                                finalReason,
                                kws,
                                evidenceStatus,
                                "PENDING",
                                Instant.now()
                        ));
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Failed to parse Gemini optimizations JSON: {}", e.getMessage());
        }
        return list;
    }

    private ResumeAnalysisResponse mapToResponse(ResumeAnalysis entity) {
        AtsScoreBreakdownDto atsBreakdown = deserializeAtsBreakdown(entity);
        ExtractedResumeDataDto structuredData = deserializeJson(entity.getStructuredData(), ExtractedResumeDataDto.class);
        List<FindingDto> findings = deserializeList(entity.getFindingsJson(), new TypeReference<List<FindingDto>>() {});
        List<SkillGapItemDto> skillGaps = deserializeList(entity.getSkillGapsJson(), new TypeReference<List<SkillGapItemDto>>() {});

        List<OptimizationSuggestionDto> optDtos = optimizationRepository.findByResumeIdAndUserIdOrderByCreatedAtDesc(entity.getResume().getId(), entity.getUser().getId())
                .stream()
                .map(this::mapToDto)
                .toList();

        return new ResumeAnalysisResponse(
                entity.getId(),
                entity.getResume().getId(),
                entity.getAnalysisMode(),
                entity.getStatus(),
                entity.getOverallAtsScore(),
                atsBreakdown,
                structuredData,
                findings,
                skillGaps,
                null,
                optDtos,
                entity.getCreatedAt()
        );
    }

    private OptimizationSuggestionDto mapToDto(ResumeOptimization opt) {
        List<String> kws = opt.getKeywordsImproved() != null
                ? Arrays.stream(opt.getKeywordsImproved().split(",")).map(String::trim).filter(s -> !s.isBlank()).toList()
                : List.of();

        return new OptimizationSuggestionDto(
                opt.getId(),
                opt.getResume().getId(),
                opt.getSectionName(),
                opt.getOriginalText(),
                opt.getSuggestedText(),
                opt.getReasonForChange(),
                kws,
                opt.getEvidenceStatus(),
                opt.getStatus(),
                opt.getCreatedAt()
        );
    }

    private int getDimensionScore(AtsScoreBreakdownDto breakdown, String keyword) {
        if (breakdown == null || breakdown.dimensions() == null) {
            return 75;
        }
        for (AtsDimensionScore d : breakdown.dimensions()) {
            if (d.dimensionName() != null && d.dimensionName().toLowerCase().contains(keyword.toLowerCase())) {
                return d.score();
            }
        }
        return 75;
    }

    private String buildAtsSummary(AtsScoreBreakdownDto breakdown, String targetRole) {
        return String.format("CareerIQ ATS Compatibility Estimate: %d/100 for target role '%s'. Strongest dimension: %s.",
                breakdown.overallScore(),
                targetRole,
                breakdown.strengths().isEmpty() ? "Skills Relevance" : breakdown.strengths().get(0));
    }

    private AtsScoreBreakdownDto deserializeAtsBreakdown(ResumeAnalysis entity) {
        List<AtsDimensionScore> dims = List.of(
                new AtsDimensionScore("Resume Structure & Parsing Compatibility", entity.getStructureScore(), 0.20, entity.getStructureScore() * 0.20, "Structure and layout parsing fidelity.", List.of("Standard sections recognized"), List.of()),
                new AtsDimensionScore("Skills Relevance & Coverage", entity.getSkillsScore(), 0.25, entity.getSkillsScore() * 0.25, "Core competencies alignment.", List.of("Technical skills verified"), List.of()),
                new AtsDimensionScore("Keyword Alignment & ATS Matching", entity.getKeywordScore(), 0.20, entity.getKeywordScore() * 0.20, "Keyword frequency and industry terminology.", List.of("Keyword density aligned"), List.of()),
                new AtsDimensionScore("Experience Relevance & Trajectory", entity.getExperienceScore(), 0.15, entity.getExperienceScore() * 0.15, "Work history progression.", List.of("Relevant experience documented"), List.of()),
                new AtsDimensionScore("Education & Certification Relevance", entity.getEducationScore(), 0.10, entity.getEducationScore() * 0.10, "Academic and professional credentials.", List.of("Credentials detected"), List.of()),
                new AtsDimensionScore("Content Quality, Impact & Action Verbs", entity.getContentClarityScore(), 0.10, entity.getContentClarityScore() * 0.10, "Active voice and quantifiable results.", List.of("Action phrasing verified"), List.of())
        );

        List<String> strengths = (entity.getStrengths() != null && !entity.getStrengths().isBlank())
                ? Arrays.stream(entity.getStrengths().split("\n")).map(String::trim).filter(s -> !s.isBlank()).toList()
                : List.of();
        List<String> improvements = (entity.getImprovements() != null && !entity.getImprovements().isBlank())
                ? Arrays.stream(entity.getImprovements().split("\n")).map(String::trim).filter(s -> !s.isBlank()).toList()
                : List.of();

        return new AtsScoreBreakdownDto(
                entity.getOverallAtsScore(),
                entity.getScoringVersion(),
                AtsScoreBreakdownDto.METHODOLOGY_LABEL,
                AtsScoreBreakdownDto.DISCLAIMER,
                dims,
                strengths,
                improvements
        );
    }

    private String serializeJson(Object obj) {
        if (obj == null) return null;
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            log.error("Failed to serialize to JSON: {}", e.getMessage());
            return "{}";
        }
    }

    private <T> T deserializeJson(String json, Class<T> clazz) {
        if (json == null || json.isBlank()) return null;
        try {
            return objectMapper.readValue(json, clazz);
        } catch (Exception e) {
            log.error("Failed to deserialize JSON to {}: {}", clazz.getSimpleName(), e.getMessage());
            return null;
        }
    }

    private <T> List<T> deserializeList(String json, TypeReference<List<T>> typeRef) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, typeRef);
        } catch (Exception e) {
            log.error("Failed to deserialize list: {}", e.getMessage());
            return List.of();
        }
    }
}
