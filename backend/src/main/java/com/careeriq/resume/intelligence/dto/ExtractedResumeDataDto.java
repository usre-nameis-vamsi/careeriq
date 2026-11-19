package com.careeriq.resume.intelligence.dto;

import java.util.List;

public record ExtractedResumeDataDto(
        PersonalInfo personalInfo,
        ProfessionalSummary summary,
        TechnicalSkills technicalSkills,
        List<ExperienceItem> experience,
        List<EducationItem> education,
        List<ProjectItem> projects,
        List<CertificationItem> certifications,
        List<String> additionalSectionsDetected,
        String parsingConfidence
) {
    public record PersonalInfo(
            String fullName,
            String email,
            String phone,
            String location,
            String linkedinUrl,
            String githubUrl,
            String portfolioUrl
    ) {}

    public record ProfessionalSummary(
            String summaryText,
            String currentRole,
            String careerObjective,
            String mainDomain
    ) {}

    public record TechnicalSkills(
            List<String> programmingLanguages,
            List<String> frameworksAndLibraries,
            List<String> databases,
            List<String> cloudPlatforms,
            List<String> developmentTools,
            List<String> testingTools,
            List<String> otherCompetencies
    ) {}

    public record ExperienceItem(
            String company,
            String jobTitle,
            String employmentPeriod,
            List<String> responsibilities,
            List<String> achievements,
            List<String> technologiesUsed
    ) {}

    public record EducationItem(
            String institution,
            String degree,
            String specialization,
            String graduationYear,
            String academicDetails
    ) {}

    public record ProjectItem(
            String name,
            String description,
            List<String> technologyStack,
            List<String> responsibilities,
            String measurableResults
    ) {}

    public record CertificationItem(
            String name,
            String issuingOrganization,
            String issueDate
    ) {}
}
