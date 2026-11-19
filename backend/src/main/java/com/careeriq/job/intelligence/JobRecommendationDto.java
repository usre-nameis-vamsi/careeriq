package com.careeriq.job.intelligence;

import java.util.List;

public record JobRecommendationDto(
        Long jobId,
        String externalJobId,
        String providerName,
        String title,
        String company,
        String location,
        String workArrangement,
        String salaryRange,
        String applicationUrl,
        int matchPercentage,
        String category, // STRONG_MATCH, GOOD_MATCH, POTENTIAL_MATCH, LOW_MATCH
        String recommendationReason,
        List<String> matchingSkills,
        List<String> criticalMissingSkills,
        String applicationPriority, // HIGH, MEDIUM, LOW
        boolean isSaved
) {}
