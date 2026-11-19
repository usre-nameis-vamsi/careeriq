package com.careeriq.resume.intelligence.dto;

import java.util.List;

public record JobMatchResponse(
        Long resumeId,
        Long jobId,
        String targetJobTitle,
        String company,
        int overallMatchPercentage,
        List<String> matchingRequirements,
        List<String> missingRequirements,
        List<String> partiallyMatchingRequirements,
        List<SkillGapItemDto> skillsToImprove,
        List<String> sectionsNeedingAttention,
        String recommendationSummary
) {
}
