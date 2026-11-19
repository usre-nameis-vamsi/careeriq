package com.careeriq.job.intelligence;

public record SkillDemandItemDto(
        String skillName,
        String category,
        int count,
        double percentage
) {}
