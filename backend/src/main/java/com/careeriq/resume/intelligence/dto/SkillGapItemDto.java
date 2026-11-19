package com.careeriq.resume.intelligence.dto;

import java.util.List;

public record SkillGapItemDto(
        String skillName,
        String category,
        String priority, // CRITICAL, HIGH, MEDIUM, LOW
        String status,   // PRESENT_IN_RESUME, PARTIALLY_DEMONSTRATED, NOT_FOUND_IN_RESUME, REQUIRES_USER_CONFIRMATION
        String resumeEvidence,
        String learningRecommendation
) {
}
