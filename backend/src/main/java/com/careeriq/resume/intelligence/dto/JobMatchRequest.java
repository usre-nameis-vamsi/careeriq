package com.careeriq.resume.intelligence.dto;

import jakarta.validation.constraints.Size;

public record JobMatchRequest(
        Long jobId,
        @Size(max = 20000, message = "Job description cannot exceed 20,000 characters")
        String jobDescription,
        String targetRole
) {
}
