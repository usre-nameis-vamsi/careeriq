package com.careeriq.resume.intelligence.dto;

public record FindingDto(
        String finding,
        String explanation,
        String severity, // INFO, WARNING, CRITICAL, EXCELLENT
        String supportingEvidence,
        String relevantSection,
        String recommendedAction,
        String confidenceLevel // HIGH, MEDIUM, LOW, NEEDS_USER_VERIFICATION
) {
}
