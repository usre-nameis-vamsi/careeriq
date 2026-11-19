package com.careeriq.resume.dto;

import com.careeriq.resume.entity.ExtractionStatus;

public record ParsedResumePreviewDto(
        String suggestedTitle,
        String candidateName,
        String candidateEmail,
        String candidatePhone,
        String targetRole,
        String summary,
        String skills,
        int experienceYears,
        String education,
        String extractedText,
        String fileOriginalName,
        Long fileSizeBytes,
        String fileContentType,
        ExtractionStatus extractionStatus,
        String extractionError
) {
}
