package com.careeriq.resume.intelligence.dto;

import jakarta.validation.constraints.Size;

public record ResumeAnalysisRequest(
        String analysisMode, // GENERAL, TARGET_ROLE, SPECIFIC_JOB, OPTIMIZATION, SKILL_GAP
        String targetRole,
        Long jobId,
        @Size(max = 20000, message = "Job description cannot exceed 20,000 characters")
        String jobDescription
) {
    public ResumeAnalysisRequest {
        if (analysisMode == null || analysisMode.isBlank()) {
            analysisMode = "GENERAL";
        }
    }
}
