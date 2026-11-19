package com.careeriq.job.dto;

import com.careeriq.job.provider.JobPosting;
import jakarta.validation.constraints.NotNull;

public record JobPostingApplyRequest(
        @NotNull(message = "Job posting is required")
        JobPosting posting,

        Long resumeId,
        String expectedSalary,
        String recruiterContact,
        String notes
) {}
