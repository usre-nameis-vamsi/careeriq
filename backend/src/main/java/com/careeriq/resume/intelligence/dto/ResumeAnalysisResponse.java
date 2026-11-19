package com.careeriq.resume.intelligence.dto;

import java.time.Instant;
import java.util.List;

public record ResumeAnalysisResponse(
        Long id,
        Long resumeId,
        String analysisMode,
        String status,
        int overallAtsScore,
        AtsScoreBreakdownDto atsBreakdown,
        ExtractedResumeDataDto structuredData,
        List<FindingDto> findings,
        List<SkillGapItemDto> skillGaps,
        JobMatchResponse jobMatch,
        List<OptimizationSuggestionDto> optimizationSuggestions,
        Instant createdAt
) {
}
