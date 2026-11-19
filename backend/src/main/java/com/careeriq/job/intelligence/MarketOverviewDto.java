package com.careeriq.job.intelligence;

import java.time.Instant;
import java.util.List;

public record MarketOverviewDto(
        int sampleSize,
        List<String> providerSources,
        String collectionPeriod,
        double remotePercentage,
        List<SkillDemandItemDto> topLanguages,
        List<SkillDemandItemDto> topFrameworks,
        List<SkillDemandItemDto> topDatabases,
        List<SkillDemandItemDto> topCloudTools,
        List<SkillDemandItemDto> topAiMlTools,
        String disclaimer,
        Instant lastRefreshedAt
) {}
