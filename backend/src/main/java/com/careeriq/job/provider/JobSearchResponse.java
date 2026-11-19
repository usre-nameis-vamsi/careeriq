package com.careeriq.job.provider;

import java.time.Instant;
import java.util.List;

public record JobSearchResponse(
        List<JobPosting> jobs,
        int totalResults,
        int page,
        int limit,
        int totalPages,
        String providerAttribution,
        String query,
        boolean isLiveFeed,
        Instant lastVerifiedAt
) {}
