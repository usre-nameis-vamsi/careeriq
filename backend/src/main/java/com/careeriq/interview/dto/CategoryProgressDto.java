package com.careeriq.interview.dto;

public record CategoryProgressDto(
        String category,
        int totalSubsections,
        int completedSubsections,
        int completionPercentage,
        long quizAttemptsCount,
        int bestScore
) {}
