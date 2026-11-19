package com.careeriq.interview.dto;

public record SubsectionOverviewDto(
        String id,
        String title,
        String category,
        int orderIndex,
        boolean learningCompleted,
        boolean quizCompleted,
        boolean fullyCompleted,
        int bestQuizScore,
        int attemptsCount
) {}
