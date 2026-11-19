package com.careeriq.security.dto;

import jakarta.validation.constraints.Pattern;

public record UserProfileUpdateRequest(
        String fullName,
        String mobileNumber,
        String headline,
        String bio,
        String currentJobRole,
        String targetRole,
        Integer yearsOfExperience,
        String skills,

        @Pattern(regexp = "^$|^(https?://)?([\\w.-]+)+([\\w.,@?^=%&:/~+#-]*[\\w@?^=%&/~+#-])?$", message = "Invalid LinkedIn URL")
        String linkedinUrl,

        @Pattern(regexp = "^$|^(https?://)?([\\w.-]+)+([\\w.,@?^=%&:/~+#-]*[\\w@?^=%&/~+#-])?$", message = "Invalid GitHub URL")
        String githubUrl,

        @Pattern(regexp = "^$|^(https?://)?([\\w.-]+)+([\\w.,@?^=%&:/~+#-]*[\\w@?^=%&/~+#-])?$", message = "Invalid Portfolio URL")
        String portfolioUrl,

        @Pattern(regexp = "^$|^(https?://)?([\\w.-]+)+([\\w.,@?^=%&:/~+#-]*[\\w@?^=%&/~+#-])?$", message = "Invalid Website URL")
        String websiteUrl
) {}
