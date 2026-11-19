package com.careeriq.resume.intelligence.dto;

import java.util.List;

public record SkillGapResponse(
        Long resumeId,
        String targetRole,
        int totalSkillsEvaluated,
        int matchedSkillsCount,
        int missingSkillsCount,
        List<SkillGapItemDto> gaps,
        List<String> priorityLearningRoadmap
) {
}
