package com.careeriq.resume.intelligence.dto;

import java.util.List;

public record AtsScoreBreakdownDto(
        int overallScore,
        String scoringVersion,
        String methodologyLabel,
        String disclaimer,
        List<AtsDimensionScore> dimensions,
        List<String> strengths,
        List<String> improvements
) {
    public static final String METHODOLOGY_LABEL = "CareerIQ ATS Compatibility Estimate";
    public static final String DISCLAIMER = "This is an estimated assessment. Actual ATS behavior varies by employer, parsing vendor, and recruitment platform.";
}
