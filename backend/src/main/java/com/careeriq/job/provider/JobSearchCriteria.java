package com.careeriq.job.provider;

public record JobSearchCriteria(
        String query,
        String location,
        String country,
        String workArrangement, // REMOTE, HYBRID, ONSITE, ALL
        String employmentType,  // Full-time, Contract, Internship, ALL
        String experienceLevel, // Entry, Mid-Senior, Lead, ALL
        Integer page,           // 1-indexed
        Integer limit,          // default 15
        String providerId       // Optional provider filter: remotive, adzuna, local, all
) {
    public JobSearchCriteria {
        if (page == null || page < 1) page = 1;
        if (limit == null || limit < 1) limit = 15;
        if (limit > 50) limit = 50;
        if (workArrangement == null || workArrangement.isBlank()) workArrangement = "ALL";
        if (employmentType == null || employmentType.isBlank()) employmentType = "ALL";
        if (experienceLevel == null || experienceLevel.isBlank()) experienceLevel = "ALL";
        if (providerId == null || providerId.isBlank()) providerId = "all";
    }
}
