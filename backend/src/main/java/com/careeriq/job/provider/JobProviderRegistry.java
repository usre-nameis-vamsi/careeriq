package com.careeriq.job.provider;

import com.careeriq.application.repository.ApplicationRepository;
import com.careeriq.job.entity.Job;
import com.careeriq.job.entity.SavedJob;
import com.careeriq.job.repository.JobRepository;
import com.careeriq.job.repository.SavedJobRepository;
import com.careeriq.job.service.JobFreshnessService;
import com.careeriq.security.AuthService;
import com.careeriq.user.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;

@Service
public class JobProviderRegistry {

    private static final Logger log = LoggerFactory.getLogger(JobProviderRegistry.class);

    private final Map<String, JobProvider> providers = new LinkedHashMap<>();
    private final JobFreshnessService freshnessService;
    private final SavedJobRepository savedJobRepository;
    private final ApplicationRepository applicationRepository;
    private final AuthService authService;

    public JobProviderRegistry(
            List<JobProvider> providerList,
            JobFreshnessService freshnessService,
            SavedJobRepository savedJobRepository,
            ApplicationRepository applicationRepository,
            AuthService authService) {
        this.freshnessService = freshnessService;
        this.savedJobRepository = savedJobRepository;
        this.applicationRepository = applicationRepository;
        this.authService = authService;

        for (JobProvider p : providerList) {
            this.providers.put(p.getProviderId().toLowerCase(), p);
            log.info("Registered Job Provider: '{}' (ID: {}, Configured: {})",
                    p.getProviderName(), p.getProviderId(), p.isConfigured());
        }
    }

    public List<JobProviderStatus> getProvidersStatus() {
        return providers.values().stream()
                .map(JobProvider::getStatus)
                .toList();
    }

    public Optional<JobProvider> getProvider(String providerId) {
        if (providerId == null) return Optional.empty();
        return Optional.ofNullable(providers.get(providerId.toLowerCase()));
    }

    /**
     * Executes job search across selected provider or all configured providers.
     * Does not hold a database transaction open during external HTTP provider calls.
     */
    public JobSearchResponse search(JobSearchCriteria criteria) {
        String target = criteria.providerId() != null ? criteria.providerId().toLowerCase() : "all";

        List<JobPosting> combined = new ArrayList<>();
        String attribution = "Multi-Provider Aggregation";
        boolean isLive = false;
        int targetTotalResults = -1;
        int targetTotalPages = -1;

        if (!"all".equals(target) && providers.containsKey(target)) {
            JobProvider provider = providers.get(target);
            if (!provider.isConfigured()) {
                throw new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.BAD_REQUEST,
                        provider.getProviderName() + " is not configured. Please configure credentials (e.g. ADZUNA_APP_ID and ADZUNA_APP_KEY) in your environment or .env file."
                );
            }
            try {
                JobSearchResponse resp = provider.searchJobs(criteria);
                if (resp != null && resp.jobs() != null) {
                    combined.addAll(resp.jobs());
                    attribution = resp.providerAttribution() != null ? resp.providerAttribution() : provider.getProviderName();
                    isLive = resp.isLiveFeed();
                    if (resp.totalResults() > resp.jobs().size()) {
                        targetTotalResults = resp.totalResults();
                        targetTotalPages = resp.totalPages();
                    }
                }
            } catch (org.springframework.web.server.ResponseStatusException rse) {
                throw rse;
            } catch (Exception e) {
                log.warn("Target provider '{}' error during search: {}", target, e.getMessage());
                throw new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.BAD_GATEWAY,
                        "Failed to retrieve jobs from " + provider.getProviderName() + ": " + e.getMessage()
                );
            }
        } else {
            // Search all configured providers (prioritizing live external feed then local)
            for (JobProvider provider : providers.values()) {
                if (provider.isConfigured()) {
                    try {
                        JobSearchResponse resp = provider.searchJobs(criteria);
                        if (resp != null && resp.jobs() != null) {
                            combined.addAll(resp.jobs());
                            if (resp.isLiveFeed()) {
                                isLive = true;
                            }
                        }
                    } catch (Exception e) {
                        log.warn("Provider '{}' threw exception during search: {}", provider.getProviderId(), e.getMessage());
                    }
                }
            }
            attribution = "CareerIQ Live Aggregated Feeds (Remotive & Local)";
        }

        // Apply deduplication and freshness status check
        List<JobPosting> deduplicated = freshnessService.deduplicate(combined);

        // Enrich with user saved/applied state if authenticated
        User currentUser = null;
        try {
            currentUser = authService.getRequiredCurrentUserEntity();
        } catch (Exception ignored) {}

        List<JobPosting> enriched = enrichWithUserState(deduplicated, currentUser);

        int totalResults = targetTotalResults > 0 ? targetTotalResults : enriched.size();
        int totalPages = targetTotalPages > 0 ? targetTotalPages : (int) Math.ceil((double) totalResults / criteria.limit());
        if (totalPages == 0) totalPages = 1;

        List<JobPosting> paged;
        if (targetTotalResults > 0) {
            // Server-side paginated provider (e.g. Adzuna) already returned the requested page slice
            paged = enriched;
        } else {
            // In-memory slicing for aggregated / unpaged providers
            int fromIndex = (criteria.page() - 1) * criteria.limit();
            paged = List.of();
            if (fromIndex < totalResults) {
                int toIndex = Math.min(fromIndex + criteria.limit(), totalResults);
                paged = enriched.subList(fromIndex, toIndex);
            }
        }

        return new JobSearchResponse(
                paged,
                totalResults,
                criteria.page(),
                criteria.limit(),
                totalPages,
                attribution,
                criteria.query(),
                isLive,
                Instant.now()
        );
    }

    private List<JobPosting> enrichWithUserState(List<JobPosting> jobs, User user) {
        if (user == null || jobs.isEmpty()) {
            return jobs;
        }

        Set<Long> savedIds = new HashSet<>(savedJobRepository.findJobIdsByUserId(user.getId()));
        Map<String, Long> externalKeyToJobId = new HashMap<>();
        Map<String, Long> canonicalUrlToJobId = new HashMap<>();
        Map<String, Long> appUrlToJobId = new HashMap<>();

        try {
            List<SavedJob> savedList = savedJobRepository.findByUserIdWithJob(user.getId());
            if (savedList != null) {
                for (SavedJob sj : savedList) {
                    Job j = sj.getJob();
                    if (j != null && j.getId() != null) {
                        savedIds.add(j.getId());
                        if (j.getProviderName() != null && j.getExternalJobId() != null) {
                            externalKeyToJobId.put(j.getProviderName().toLowerCase() + ":" + j.getExternalJobId().trim(), j.getId());
                        }
                        if (j.getCanonicalUrl() != null && !j.getCanonicalUrl().isBlank()) {
                            canonicalUrlToJobId.put(normalizeUrl(j.getCanonicalUrl()), j.getId());
                        }
                        if (j.getApplicationUrl() != null && !j.getApplicationUrl().isBlank()) {
                            appUrlToJobId.put(normalizeUrl(j.getApplicationUrl()), j.getId());
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.debug("Non-critical issue reading saved jobs list: {}", e.getMessage());
        }

        Set<String> appliedJobUrls = new HashSet<>();
        try {
            for (String url : applicationRepository.findAppliedJobUrlsByUserId(user.getId())) {
                if (url != null && !url.isBlank()) {
                    appliedJobUrls.add(normalizeUrl(url));
                }
            }
        } catch (Exception e) {
            log.debug("Non-critical issue reading applied job urls: {}", e.getMessage());
        }

        return jobs.stream().map(j -> {
            Long resolvedId = j.id();
            boolean saved = (resolvedId != null && savedIds.contains(resolvedId));

            if (!saved && j.providerName() != null && j.externalJobId() != null) {
                String extKey = j.providerName().toLowerCase() + ":" + j.externalJobId().trim();
                if (externalKeyToJobId.containsKey(extKey)) {
                    saved = true;
                    if (resolvedId == null) {
                        resolvedId = externalKeyToJobId.get(extKey);
                    }
                }
            }

            if (!saved && j.canonicalUrl() != null && !j.canonicalUrl().isBlank()) {
                String norm = normalizeUrl(j.canonicalUrl());
                if (canonicalUrlToJobId.containsKey(norm)) {
                    saved = true;
                    if (resolvedId == null) {
                        resolvedId = canonicalUrlToJobId.get(norm);
                    }
                }
            }

            if (!saved && j.applicationUrl() != null && !j.applicationUrl().isBlank()) {
                String norm = normalizeUrl(j.applicationUrl());
                if (appUrlToJobId.containsKey(norm)) {
                    saved = true;
                    if (resolvedId == null) {
                        resolvedId = appUrlToJobId.get(norm);
                    }
                }
            }

            boolean applied = false;
            if (j.applicationUrl() != null && !j.applicationUrl().isBlank()) {
                applied = appliedJobUrls.contains(normalizeUrl(j.applicationUrl()));
            }
            if (!applied && j.canonicalUrl() != null && !j.canonicalUrl().isBlank()) {
                applied = appliedJobUrls.contains(normalizeUrl(j.canonicalUrl()));
            }

            return new JobPosting(
                    resolvedId,
                    j.externalJobId(),
                    j.providerName(),
                    j.title(),
                    j.company(),
                    j.location(),
                    j.workArrangement(),
                    j.employmentType(),
                    j.experienceLevel(),
                    j.salaryRange(),
                    j.salaryMin(),
                    j.salaryMax(),
                    j.salaryCurrency(),
                    j.description(),
                    j.requiredSkills(),
                    j.preferredSkills(),
                    j.applicationUrl(),
                    j.canonicalUrl(),
                    j.employerLogoUrl(),
                    j.postedDate(),
                    j.expiresAt(),
                    j.lastVerifiedAt(),
                    j.status(),
                    saved,
                    applied
            );
        }).toList();
    }

    private String normalizeUrl(String url) {
        if (url == null) return "";
        return url.toLowerCase()
                .replaceAll("^https?://(www\\.)?", "")
                .replaceAll("[?&]utm_[^&]+", "")
                .replaceAll("/+$", "")
                .trim();
    }
}
