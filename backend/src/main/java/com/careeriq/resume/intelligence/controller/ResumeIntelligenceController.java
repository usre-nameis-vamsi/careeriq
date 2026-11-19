package com.careeriq.resume.intelligence.controller;

import com.careeriq.resume.intelligence.dto.*;
import com.careeriq.resume.intelligence.service.ResumeIntelligenceService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/resumes/{resumeId}")
public class ResumeIntelligenceController {

    private static final Logger log = LoggerFactory.getLogger(ResumeIntelligenceController.class);

    private final ResumeIntelligenceService intelligenceService;

    public ResumeIntelligenceController(ResumeIntelligenceService intelligenceService) {
        this.intelligenceService = intelligenceService;
    }

    /**
     * Get high-level resume intelligence overview and latest scores.
     */
    @GetMapping("/intelligence")
    public ResponseEntity<ResumeIntelligenceSummaryDto> getResumeSummary(@PathVariable Long resumeId) {
        log.debug("Fetching intelligence summary for resume ID: {}", resumeId);
        ResumeIntelligenceSummaryDto summary = intelligenceService.getResumeSummary(resumeId);
        return ResponseEntity.ok(summary);
    }

    /**
     * Trigger an evidence-based AI analysis for the resume.
     */
    @PostMapping("/analyze")
    public ResponseEntity<ResumeAnalysisResponse> analyzeResume(
            @PathVariable Long resumeId,
            @Valid @RequestBody(required = false) ResumeAnalysisRequest request) {
        log.info("Triggering AI resume analysis for resume ID: {}", resumeId);
        ResumeAnalysisRequest effectiveRequest = (request != null)
                ? request
                : new ResumeAnalysisRequest("GENERAL", null, null, null);
        ResumeAnalysisResponse response = intelligenceService.analyzeResume(resumeId, effectiveRequest);
        return ResponseEntity.ok(response);
    }

    /**
     * Retrieve paginated history of past analyses for this resume.
     */
    @GetMapping("/analyses")
    public ResponseEntity<Page<ResumeAnalysisResponse>> listAnalyses(
            @PathVariable Long resumeId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        Page<ResumeAnalysisResponse> analyses = intelligenceService.listAnalyses(resumeId, pageable);
        return ResponseEntity.ok(analyses);
    }

    /**
     * Retrieve a specific analysis report by ID.
     */
    @GetMapping("/analyses/{analysisId}")
    public ResponseEntity<ResumeAnalysisResponse> getAnalysisById(
            @PathVariable Long resumeId,
            @PathVariable Long analysisId) {
        ResumeAnalysisResponse response = intelligenceService.getAnalysisById(resumeId, analysisId);
        return ResponseEntity.ok(response);
    }

    /**
     * Compare resume against a saved job or custom job description.
     */
    @PostMapping("/match-job")
    public ResponseEntity<JobMatchResponse> matchJob(
            @PathVariable Long resumeId,
            @Valid @RequestBody JobMatchRequest request) {
        log.info("Matching resume ID: {} against target job", resumeId);
        JobMatchResponse response = intelligenceService.matchJob(resumeId, request);
        return ResponseEntity.ok(response);
    }

    /**
     * Evaluate skill gaps and learning priorities for target role.
     */
    @PostMapping("/skill-gap")
    public ResponseEntity<SkillGapResponse> getSkillGaps(
            @PathVariable Long resumeId,
            @RequestParam(required = false) String targetRole) {
        SkillGapResponse response = intelligenceService.computeSkillGaps(resumeId, targetRole);
        return ResponseEntity.ok(response);
    }

    /**
     * Generate AI-powered bullet-point rewrites with STAR formatting and evidence protection.
     */
    @PostMapping("/optimize")
    public ResponseEntity<List<OptimizationSuggestionDto>> optimizeResume(
            @PathVariable Long resumeId,
            @RequestBody(required = false) ResumeOptimizationRequest request) {
        log.info("Generating bullet optimizations for resume ID: {}", resumeId);
        ResumeOptimizationRequest effectiveReq = (request != null)
                ? request
                : new ResumeOptimizationRequest(null, null, "IMPACT");
        List<OptimizationSuggestionDto> suggestions = intelligenceService.optimizeResume(resumeId, effectiveReq);
        return ResponseEntity.ok(suggestions);
    }

    /**
     * Accept an optimization suggestion.
     */
    @PostMapping("/optimize/{suggestionId}/accept")
    public ResponseEntity<OptimizationSuggestionDto> acceptOptimization(
            @PathVariable Long resumeId,
            @PathVariable Long suggestionId) {
        OptimizationSuggestionDto accepted = intelligenceService.acceptOptimization(resumeId, suggestionId);
        return ResponseEntity.ok(accepted);
    }

    /**
     * Reject an optimization suggestion.
     */
    @PostMapping("/optimize/{suggestionId}/reject")
    public ResponseEntity<OptimizationSuggestionDto> rejectOptimization(
            @PathVariable Long resumeId,
            @PathVariable Long suggestionId) {
        OptimizationSuggestionDto rejected = intelligenceService.rejectOptimization(resumeId, suggestionId);
        return ResponseEntity.ok(rejected);
    }
}
