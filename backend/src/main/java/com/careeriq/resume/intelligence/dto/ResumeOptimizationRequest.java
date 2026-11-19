package com.careeriq.resume.intelligence.dto;

import java.util.List;

public record ResumeOptimizationRequest(
        String targetRole,
        List<String> specificBullets,
        String focusArea // IMPACT, KEYWORDS, CLARITY, STAR_METHOD
) {
}
