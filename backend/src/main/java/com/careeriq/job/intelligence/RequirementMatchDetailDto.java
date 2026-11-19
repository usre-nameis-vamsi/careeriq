package com.careeriq.job.intelligence;

public record RequirementMatchDetailDto(
        String requirement,
        String requirementType, // MANDATORY, PREFERRED, OPTIONAL
        String matchStatus,     // MATCHED, PARTIALLY_MATCHED, NOT_FOUND_IN_RESUME, NEEDS_USER_CONFIRMATION
        String supportingEvidence,
        String explanation,
        String recommendedAction
) {}
