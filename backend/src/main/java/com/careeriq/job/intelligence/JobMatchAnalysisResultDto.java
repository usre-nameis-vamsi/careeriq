package com.careeriq.job.intelligence;

import java.time.Instant;
import java.util.List;

public record JobMatchAnalysisResultDto(
        Long id,
        Long resumeId,
        Long jobId,
        String jobTitle,
        String companyName,
        int overallMatchScore,
        int skillsMatchScore,
        int experienceRelevanceScore,
        int keywordAlignmentScore,
        int educationAlignmentScore,
        int mandatoryCoverageScore,
        int preferredCoverageScore,
        String scoreCalculationExplanation,
        List<RequirementMatchDetailDto> requirements,
        List<String> matchingSkills,
        List<String> missingSkills,
        List<String> learningRecommendations,
        Instant createdAt
) {}
