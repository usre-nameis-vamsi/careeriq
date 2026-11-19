package com.careeriq.security.dto;

import java.time.OffsetDateTime;

public record UserProfileFullDto(
        Long id,
        String email,
        String fullName,
        String mobileNumber,
        String role,
        OffsetDateTime createdAt,

        // Professional overview
        String headline,
        String bio,
        String currentJobRole,
        String targetRole,
        Integer yearsOfExperience,
        String skills,

        // Social and professional links
        String linkedinUrl,
        String githubUrl,
        String portfolioUrl,
        String websiteUrl,

        // Real Activity stats
        long resumesCount,
        long savedJobsCount,
        long applicationsCount,
        long matchAnalysesCount,
        long completedSubsectionsCount,
        long totalQuizzesAttempted,

        // Real Insights
        int interviewProgressPercentage,
        int averageQuizScore,
        int bestQuizScore
) {}
