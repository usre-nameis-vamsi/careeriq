package com.careeriq.interview.dto;

import jakarta.validation.constraints.NotBlank;

public record StartQuizRequest(
        @NotBlank(message = "Category is required")
        String category,

        @NotBlank(message = "Subsection ID is required")
        String subsectionId,

        String difficulty
) {}
