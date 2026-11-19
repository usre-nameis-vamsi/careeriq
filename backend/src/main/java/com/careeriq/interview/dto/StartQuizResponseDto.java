package com.careeriq.interview.dto;

import java.util.List;

public record StartQuizResponseDto(
        Long attemptId,
        String category,
        String subsectionId,
        String subsectionTitle,
        String difficulty,
        int attemptNumber,
        int totalQuestions,
        int timeLimitSeconds,
        int remainingAttempts,
        List<QuizQuestionDto> questions
) {}
