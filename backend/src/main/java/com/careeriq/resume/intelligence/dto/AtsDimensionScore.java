package com.careeriq.resume.intelligence.dto;

import java.util.List;

public record AtsDimensionScore(
        String dimensionName,
        int score,
        double weight,
        double pointsEarned,
        String explanation,
        List<String> evidenceUsed,
        List<String> recommendations
) {
}
