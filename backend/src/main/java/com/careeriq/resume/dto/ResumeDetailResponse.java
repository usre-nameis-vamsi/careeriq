package com.careeriq.resume.dto;

import com.careeriq.resume.entity.ExtractionStatus;
import com.careeriq.resume.entity.Resume;

import java.time.Instant;

public record ResumeDetailResponse(
        Long id,
        String title,
        String candidateName,
        String candidateEmail,
        String candidatePhone,
        String targetRole,
        String summary,
        String skills,
        int experienceYears,
        String education,
        String fileOriginalName,
        String fileContentType,
        Long fileSizeBytes,
        ExtractionStatus extractionStatus,
        String extractedText,
        String extractionError,
        boolean hasFile,
        Instant createdAt,
        Instant updatedAt
) {
    public static ResumeDetailResponse fromEntity(Resume resume) {
        return new ResumeDetailResponse(
                resume.getId(),
                resume.getTitle(),
                resume.getCandidateName(),
                resume.getCandidateEmail(),
                resume.getCandidatePhone(),
                resume.getTargetRole(),
                resume.getSummary(),
                resume.getSkills(),
                resume.getExperienceYears(),
                resume.getEducation(),
                resume.getFileOriginalName(),
                resume.getFileContentType(),
                resume.getFileSizeBytes(),
                resume.getExtractionStatus(),
                resume.getExtractedText(),
                resume.getExtractionError(),
                resume.getFileStorageName() != null && !resume.getFileStorageName().isBlank(),
                resume.getCreatedAt(),
                resume.getUpdatedAt()
        );
    }
}
