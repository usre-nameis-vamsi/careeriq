package com.careeriq.job.dto;

public record JobApplyRequest(
        Long resumeId,
        String expectedSalary,
        String recruiterContact,
        String notes
) {}
