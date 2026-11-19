package com.careeriq.resume.intelligence.dto;

import java.time.Instant;
import java.util.List;

public record OptimizationSuggestionDto(
        Long id,
        Long resumeId,
        String sectionName,
        String originalText,
        String suggestedText,
        String reasonForChange,
        List<String> keywordsImproved,
        String evidenceStatus, // PRESERVED, NEEDS_USER_METRICS, CLARIFIED
        String status,         // PENDING, ACCEPTED, REJECTED
        Instant createdAt
) {
}
