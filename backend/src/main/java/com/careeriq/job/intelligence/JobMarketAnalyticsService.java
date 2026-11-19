package com.careeriq.job.intelligence;

import com.careeriq.job.entity.JobMarketSnapshot;
import com.careeriq.job.provider.JobPosting;
import com.careeriq.job.provider.JobProviderRegistry;
import com.careeriq.job.provider.JobSearchCriteria;
import com.careeriq.job.provider.JobSearchResponse;
import com.careeriq.job.repository.JobMarketSnapshotRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

@Service
public class JobMarketAnalyticsService {

    private static final Logger log = LoggerFactory.getLogger(JobMarketAnalyticsService.class);

    private final JobProviderRegistry providerRegistry;
    private final JobSkillTaxonomyService taxonomyService;
    private final JobMarketSnapshotRepository snapshotRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private volatile MarketOverviewDto cachedOverview;
    private volatile Instant lastRefreshed = Instant.MIN;
    private static final Duration CACHE_TTL = Duration.ofMinutes(30);

    public JobMarketAnalyticsService(
            JobProviderRegistry providerRegistry,
            JobSkillTaxonomyService taxonomyService,
            JobMarketSnapshotRepository snapshotRepository) {
        this.providerRegistry = providerRegistry;
        this.taxonomyService = taxonomyService;
        this.snapshotRepository = snapshotRepository;
    }

    public MarketOverviewDto getMarketOverview() {
        if (cachedOverview != null && Duration.between(lastRefreshed, Instant.now()).compareTo(CACHE_TTL) < 0) {
            return cachedOverview;
        }

        // Check if database has a fresh snapshot
        Optional<JobMarketSnapshot> existing = snapshotRepository.findFirstByOrderByLastRefreshedAtDesc();
        if (existing.isPresent()) {
            JobMarketSnapshot s = existing.get();
            if (Duration.between(s.getLastRefreshedAt(), Instant.now()).compareTo(CACHE_TTL) < 0) {
                cachedOverview = mapSnapshotToDto(s);
                lastRefreshed = s.getLastRefreshedAt();
                return cachedOverview;
            }
        }

        // Compute fresh snapshot from live provider feed
        MarketOverviewDto computed = computeMarketOverview();
        saveSnapshot(computed);
        cachedOverview = computed;
        lastRefreshed = Instant.now();

        return computed;
    }

    public List<SkillDemandItemDto> getTopSkills() {
        MarketOverviewDto overview = getMarketOverview();
        List<SkillDemandItemDto> all = new ArrayList<>();
        all.addAll(overview.topLanguages());
        all.addAll(overview.topFrameworks());
        all.addAll(overview.topCloudTools());
        all.addAll(overview.topDatabases());
        all.addAll(overview.topAiMlTools());

        all.sort(Comparator.comparingInt(SkillDemandItemDto::count).reversed());
        return all.stream().limit(25).toList();
    }

    private MarketOverviewDto computeMarketOverview() {
        // Query a broad sample of current live postings from Remotive / active providers
        JobSearchResponse resp = providerRegistry.search(new JobSearchCriteria("engineer", null, null, "ALL", "ALL", "ALL", 1, 50, "all"));
        List<JobPosting> sample = resp.jobs();
        int totalSample = sample.size();
        if (totalSample == 0) {
            // Fallback to general software search
            resp = providerRegistry.search(new JobSearchCriteria("developer", null, null, "ALL", "ALL", "ALL", 1, 50, "all"));
            sample = resp.jobs();
            totalSample = sample.size();
        }

        Map<String, Integer> langCounts = new HashMap<>();
        Map<String, Integer> frameworkCounts = new HashMap<>();
        Map<String, Integer> dbCounts = new HashMap<>();
        Map<String, Integer> cloudCounts = new HashMap<>();
        Map<String, Integer> aiCounts = new HashMap<>();

        int remoteCount = 0;

        for (JobPosting job : sample) {
            if ("REMOTE".equalsIgnoreCase(job.workArrangement()) ||
                    (job.location() != null && job.location().toLowerCase().contains("remote"))) {
                remoteCount++;
            }

            String fullContent = job.title() + " " + (job.description() != null ? job.description() : "") + " "
                    + (job.requiredSkills() != null ? String.join(" ", job.requiredSkills()) : "");

            List<String> skills = taxonomyService.extractKnownSkills(fullContent);

            for (String skill : skills) {
                classifyAndCount(skill, langCounts, frameworkCounts, dbCounts, cloudCounts, aiCounts);
            }
        }

        double remotePct = totalSample > 0 ? Math.round(((double) remoteCount / totalSample) * 1000.0) / 10.0 : 100.0;

        List<SkillDemandItemDto> topLangs = toDemandList(langCounts, "Languages", totalSample);
        List<SkillDemandItemDto> topFrameworks = toDemandList(frameworkCounts, "Frameworks", totalSample);
        List<SkillDemandItemDto> topDatabases = toDemandList(dbCounts, "Databases", totalSample);
        List<SkillDemandItemDto> topCloud = toDemandList(cloudCounts, "Cloud & DevOps", totalSample);
        List<SkillDemandItemDto> topAi = toDemandList(aiCounts, "AI & Machine Learning", totalSample);

        String disclaimer = String.format(
                "CareerIQ Market Intelligence analyzes real-world vacancies retrieved directly from live verified providers (%s). " +
                "Sample size: %d live vacancies analyzed. Data represents employer requirements observed in currently available vacancies, " +
                "not an exhaustive macroeconomic labour survey.",
                resp.providerAttribution(), totalSample
        );

        return new MarketOverviewDto(
                totalSample,
                List.of(resp.providerAttribution()),
                "Live Current Market Feed",
                remotePct,
                topLangs,
                topFrameworks,
                topDatabases,
                topCloud,
                topAi,
                disclaimer,
                Instant.now()
        );
    }

    private void classifyAndCount(
            String skill,
            Map<String, Integer> langCounts,
            Map<String, Integer> frameworkCounts,
            Map<String, Integer> dbCounts,
            Map<String, Integer> cloudCounts,
            Map<String, Integer> aiCounts) {

        for (JobSkillTaxonomyService.TaxonomyCategory cat : taxonomyService.getCategories()) {
            if (cat.canonicalSkills().contains(skill)) {
                switch (cat.categoryName()) {
                    case "Languages" -> langCounts.merge(skill, 1, Integer::sum);
                    case "Frameworks" -> frameworkCounts.merge(skill, 1, Integer::sum);
                    case "Databases" -> dbCounts.merge(skill, 1, Integer::sum);
                    case "Cloud & DevOps" -> cloudCounts.merge(skill, 1, Integer::sum);
                    case "AI & Machine Learning" -> aiCounts.merge(skill, 1, Integer::sum);
                }
                return;
            }
        }
    }

    private List<SkillDemandItemDto> toDemandList(Map<String, Integer> counts, String category, int totalSample) {
        List<SkillDemandItemDto> list = new ArrayList<>();
        int sampleDivisor = Math.max(1, totalSample);

        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            double pct = Math.round(((double) entry.getValue() / sampleDivisor) * 1000.0) / 10.0;
            list.add(new SkillDemandItemDto(entry.getKey(), category, entry.getValue(), pct));
        }

        list.sort(Comparator.comparingInt(SkillDemandItemDto::count).reversed());
        return list.stream().limit(8).toList();
    }

    private void saveSnapshot(MarketOverviewDto dto) {
        try {
            JobMarketSnapshot snapshot = new JobMarketSnapshot(
                    dto.providerSources().isEmpty() ? "REMOTIVE" : dto.providerSources().get(0),
                    dto.sampleSize(),
                    dto.collectionPeriod(),
                    objectMapper.writeValueAsString(dto.topLanguages()),
                    objectMapper.writeValueAsString(dto.topFrameworks()),
                    objectMapper.writeValueAsString(dto.topDatabases()),
                    objectMapper.writeValueAsString(dto.topCloudTools()),
                    objectMapper.writeValueAsString(dto.topAiMlTools()),
                    BigDecimal.valueOf(dto.remotePercentage())
            );
            snapshotRepository.save(snapshot);
        } catch (Exception e) {
            log.warn("Failed to persist job market snapshot: {}", e.getMessage());
        }
    }

    private MarketOverviewDto mapSnapshotToDto(JobMarketSnapshot s) {
        List<SkillDemandItemDto> langs = deserializeList(s.getTopLanguagesJson());
        List<SkillDemandItemDto> frameworks = deserializeList(s.getTopFrameworksJson());
        List<SkillDemandItemDto> dbs = deserializeList(s.getTopDatabasesJson());
        List<SkillDemandItemDto> cloud = deserializeList(s.getTopCloudToolsJson());
        List<SkillDemandItemDto> ai = deserializeList(s.getTopAiMlToolsJson());

        String disclaimer = String.format(
                "CareerIQ Market Intelligence analyzes real-world vacancies retrieved directly from live verified providers (%s). " +
                "Sample size: %d live vacancies analyzed. Data represents employer requirements observed in currently available vacancies.",
                s.getProviderName(), s.getSampleSize()
        );

        return new MarketOverviewDto(
                s.getSampleSize(),
                List.of(s.getProviderName()),
                s.getCollectionPeriod() != null ? s.getCollectionPeriod() : "Live Feed",
                s.getRemotePercentage() != null ? s.getRemotePercentage().doubleValue() : 100.0,
                langs,
                frameworks,
                dbs,
                cloud,
                ai,
                disclaimer,
                s.getLastRefreshedAt()
        );
    }

    private List<SkillDemandItemDto> deserializeList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<List<SkillDemandItemDto>>() {});
        } catch (Exception e) {
            return List.of();
        }
    }
}
