package com.careeriq.interview.dto;

import java.util.Map;

public record CurriculumProgressSummaryDto(
        int overallCompletionPercentage,
        int totalSubsections,
        int completedSubsections,
        long totalQuizzesAttempted,
        int averageQuizScore,
        int bestQuizScore,
        Map<String, CategoryProgressDto> categories
) {}
