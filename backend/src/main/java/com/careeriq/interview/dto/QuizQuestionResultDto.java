package com.careeriq.interview.dto;

public record QuizQuestionResultDto(
        int index,
        String questionText,
        String optionA,
        String optionB,
        String optionC,
        String optionD,
        String selectedOption,
        String correctOption,
        boolean isCorrect,
        String explanation
) {}
