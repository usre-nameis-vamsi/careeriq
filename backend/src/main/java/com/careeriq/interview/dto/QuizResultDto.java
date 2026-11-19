package com.careeriq.interview.dto;

import java.time.OffsetDateTime;
import java.util.List;

public record QuizResultDto(
        Long attemptId,
        String category,
        String subsectionId,
        String subsectionTitle,
        String difficulty,
        int attemptNumber,
        int totalQuestions,
        int correctAnswers,
        int scorePercentage,
        boolean passed,
        int timeSpentSeconds,
        String status,
        OffsetDateTime startedAt,
        OffsetDateTime submittedAt,
        int remainingAttempts,
        int bestScore,
        boolean isSubsectionFullyCompleted,
        List<QuizQuestionResultDto> questions
) {}
