package com.careeriq.interview.dto;

public record QuizQuestionDto(
        int index,
        String questionText,
        String optionA,
        String optionB,
        String optionC,
        String optionD,
        String selectedOption
) {}
