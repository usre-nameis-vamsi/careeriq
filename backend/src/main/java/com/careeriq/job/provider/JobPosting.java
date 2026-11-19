package com.careeriq.job.provider;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record JobPosting(
        Long id,
        String externalJobId,
        String providerName,
        String title,
        String company,
        String location,
        String workArrangement,
        String employmentType,
        String experienceLevel,
        String salaryRange,
        BigDecimal salaryMin,
        BigDecimal salaryMax,
        String salaryCurrency,
        String description,
        List<String> requiredSkills,
        List<String> preferredSkills,
        String applicationUrl,
        String canonicalUrl,
        String employerLogoUrl,
        Instant postedDate,
        Instant expiresAt,
        Instant lastVerifiedAt,
        String status,
        boolean isSaved,
        boolean isApplied
) {
    public String getEligibilityBadge() {
        if (location == null || location.isBlank()) {
            return "Worldwide";
        }
        String locLower = location.toLowerCase();

        // Check for Indian locations
        if (locLower.contains("india") || locLower.contains("bengaluru") || locLower.contains("bangalore")
                || locLower.contains("hyderabad") || locLower.contains("chennai") || locLower.contains("mumbai")
                || locLower.contains("pune") || locLower.contains("delhi") || locLower.contains("noida")
                || locLower.contains("gurgaon") || locLower.contains("gurugram") || locLower.contains("telangana")
                || locLower.contains("andhra") || locLower.contains("karnataka")) {
            if ("REMOTE".equalsIgnoreCase(workArrangement) || locLower.contains("remote")) {
                return "Remote — India Eligible";
            }
            return "India Only";
        }

        // Worldwide
        if (locLower.contains("worldwide") || locLower.contains("anywhere") || locLower.contains("global") || locLower.contains("apac")) {
            return "Worldwide";
        }

        // USA
        if (locLower.contains("usa") || locLower.contains("us only") || locLower.contains("united states")
                || locLower.contains("u.s.")) {
            return "USA Only";
        }

        if ("REMOTE".equalsIgnoreCase(workArrangement) || locLower.contains("remote")) {
            return "Remote — India Eligible";
        }

        return "Location Restricted";
    }

    public JobPosting withSaved(boolean saved, Long persistentId) {
        return new JobPosting(
                persistentId != null ? persistentId : this.id,
                this.externalJobId,
                this.providerName,
                this.title,
                this.company,
                this.location,
                this.workArrangement,
                this.employmentType,
                this.experienceLevel,
                this.salaryRange,
                this.salaryMin,
                this.salaryMax,
                this.salaryCurrency,
                this.description,
                this.requiredSkills,
                this.preferredSkills,
                this.applicationUrl,
                this.canonicalUrl,
                this.employerLogoUrl,
                this.postedDate,
                this.expiresAt,
                this.lastVerifiedAt,
                this.status,
                saved,
                this.isApplied
        );
    }
}
