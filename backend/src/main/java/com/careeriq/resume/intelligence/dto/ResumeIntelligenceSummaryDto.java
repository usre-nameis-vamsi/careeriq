package com.careeriq.resume.intelligence.dto;

import java.time.Instant;
import java.util.List;

public record ResumeIntelligenceSummaryDto(
        Long resumeId,
        String resumeTitle,
        String candidateName,
        String targetRole,
        String extractionStatus,
        boolean hasDocumentFile,
        Integer latestOverallAtsScore,
        AtsScoreBreakdownDto latestAtsBreakdown,
        long totalAnalysesCount,
        long pendingOptimizationsCount,
        Instant lastAnalyzedAt,
        List<String> detectedTopSkills
) {
}
