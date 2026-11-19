package com.careeriq.job.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record MatchDescriptionRequest(
        @NotNull(message = "Resume ID is required")
        Long resumeId,

        String targetTitle,

        String company,

        @NotBlank(message = "Job description cannot be empty")
        String description
) {}
