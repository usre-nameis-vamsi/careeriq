package com.careeriq.interview.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record SubmitAnswerRequest(
        @NotNull(message = "Question index is required")
        Integer questionIndex,

        @NotBlank(message = "Selected option is required")
        @Pattern(regexp = "^[A-Da-d]$", message = "Option must be A, B, C, or D")
        String selectedOption
) {}
