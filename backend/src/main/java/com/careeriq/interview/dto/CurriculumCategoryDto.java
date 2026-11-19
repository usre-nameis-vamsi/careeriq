package com.careeriq.interview.dto;

import java.util.List;

public record CurriculumCategoryDto(
        String name,
        int totalSubsections,
        int completedSubsections,
        int progressPercentage,
        List<SubsectionOverviewDto> subsections
) {}
