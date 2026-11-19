package com.careeriq.job.intelligence;

import java.util.List;

public record ParsedJobDescriptionDto(
        String jobTitle,
        String company,
        String location,
        String workArrangement,
        String employmentType,
        Integer experienceMinYears,
        Integer experiencePreferredYears,
        List<String> requiredSkills,
        List<String> preferredSkills,
        List<String> responsibilities,
        String educationRequirements,
        List<String> certifications,
        List<String> toolsAndPlatforms,
        List<String> domainKnowledge,
        boolean isAiParsed
) {}
