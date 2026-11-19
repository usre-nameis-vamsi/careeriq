package com.careeriq.interview.dto;

import java.util.List;

public record LearningContentDto(
        String subsectionId,
        String title,
        String category,
        String difficulty,
        String introduction,
        String detailedExplanation,
        List<String> keyConcepts,
        String practicalExamples,
        String codeSnippet,
        List<String> realWorldApplications,
        List<String> commonInterviewQuestions,
        List<String> importantMistakes,
        List<String> keyTakeaways,
        boolean learningCompleted,
        boolean quizCompleted,
        int bestQuizScore,
        int attemptsCount,
        int remainingAttempts
) {}
