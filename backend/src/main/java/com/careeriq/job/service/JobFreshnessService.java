package com.careeriq.job.service;

import com.careeriq.job.entity.Job;
import com.careeriq.job.provider.JobPosting;
import com.careeriq.job.repository.JobRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

@Service
public class JobFreshnessService {

    private static final Logger log = LoggerFactory.getLogger(JobFreshnessService.class);

    private final JobRepository jobRepository;
    private final int staleThresholdDays;

    public JobFreshnessService(
            JobRepository jobRepository,
            @Value("${app.jobs.freshness.stale-threshold-days:14}") int staleThresholdDays) {
        this.jobRepository = jobRepository;
        this.staleThresholdDays = staleThresholdDays;
    }

    /**
     * Determines job status based on verification date and expiration.
     */
    public String evaluateStatus(Instant lastVerifiedAt, Instant expiresAt) {
        Instant now = Instant.now();
        if (expiresAt != null && expiresAt.isBefore(now)) {
            return "EXPIRED";
        }
        if (lastVerifiedAt == null) {
            return "UNKNOWN";
        }
        long daysSinceVerified = Duration.between(lastVerifiedAt, now).toDays();
        if (daysSinceVerified > staleThresholdDays) {
            return "STALE";
        }
        return "ACTIVE";
    }

    /**
     * Deduplicates a list of JobPosting items based on canonical URL or (providerName, externalJobId).
     */
    public List<JobPosting> deduplicate(List<JobPosting> jobs) {
        if (jobs == null || jobs.isEmpty()) {
            return List.of();
        }

        Map<String, JobPosting> seenKeys = new LinkedHashMap<>();
        for (JobPosting j : jobs) {
            String key = null;
            if (j.canonicalUrl() != null && !j.canonicalUrl().isBlank()) {
                key = "url:" + normalizeUrl(j.canonicalUrl());
            } else if (j.providerName() != null && j.externalJobId() != null) {
                key = "prov:" + j.providerName().toLowerCase() + ":" + j.externalJobId().trim();
            } else {
                key = "title_comp:" + j.title().toLowerCase() + ":" + j.company().toLowerCase();
            }

            if (!seenKeys.containsKey(key)) {
                // Evaluate freshness status on the fly
                String freshStatus = evaluateStatus(j.lastVerifiedAt(), j.expiresAt());
                JobPosting refreshed = new JobPosting(
                        j.id(),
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
                        freshStatus,
                        j.isSaved(),
                        j.isApplied()
                );
                seenKeys.put(key, refreshed);
            }
        }

        return new ArrayList<>(seenKeys.values());
    }

    /**
     * Persists or updates a live provider job into the local PostgreSQL table if not already present.
     * Returns the persistent Job entity (reused or newly saved) for foreign key associations.
     */
    @Transactional
    public Job syncOrPersist(JobPosting posting) {
        String safeAppUrl = sanitizeUrl(posting.applicationUrl());
        String safeCanUrl = sanitizeUrl(posting.canonicalUrl());
        if (safeCanUrl == null) {
            safeCanUrl = safeAppUrl;
        }

        Job job = null;
        if (posting.id() != null) {
            job = jobRepository.findById(posting.id()).orElse(null);
        }

        if (job == null && posting.providerName() != null && posting.externalJobId() != null) {
            job = jobRepository.findByProviderNameAndExternalJobId(
                    posting.providerName(), posting.externalJobId()).orElse(null);
        }

        if (job == null && safeCanUrl != null && !safeCanUrl.isBlank()) {
            job = jobRepository.findByCanonicalUrl(safeCanUrl).orElse(null);
        }

        if (job != null) {
            job.setLastVerifiedAt(Instant.now());
            job.setJobStatus(evaluateStatus(job.getLastVerifiedAt(), job.getExpiresAt()));

            if (safeAppUrl != null && !safeAppUrl.isBlank() && !isGenericFallbackUrl(safeAppUrl)) {
                job.setApplicationUrl(safeAppUrl);
            }
            if (safeCanUrl != null && !safeCanUrl.isBlank() && !isGenericFallbackUrl(safeCanUrl)) {
                job.setCanonicalUrl(safeCanUrl);
            }
            if (posting.title() != null && !posting.title().isBlank()) {
                job.setTitle(posting.title().trim());
            }
            if (posting.company() != null && !posting.company().isBlank()) {
                job.setCompany(posting.company().trim());
            }
            if (posting.salaryRange() != null && !posting.salaryRange().isBlank()) {
                job.setSalaryRange(posting.salaryRange().trim());
            }
            return jobRepository.save(job);
        }

        // Create new global Job entity
        Job newJob = new Job(
                posting.title(),
                posting.company(),
                posting.description() != null ? posting.description() : "No description provided.",
                posting.requiredSkills() != null ? String.join(", ", posting.requiredSkills()) : "",
                posting.preferredSkills() != null ? String.join(", ", posting.preferredSkills()) : "",
                posting.location(),
                posting.employmentType(),
                posting.experienceLevel(),
                posting.salaryRange(),
                safeAppUrl
        );
        newJob.setProviderName(posting.providerName() != null ? posting.providerName() : "EXTERNAL");
        newJob.setExternalJobId(posting.externalJobId());
        newJob.setCanonicalUrl(safeCanUrl);
        newJob.setWorkArrangement(posting.workArrangement() != null ? posting.workArrangement() : "REMOTE");
        newJob.setSalaryMin(posting.salaryMin());
        newJob.setSalaryMax(posting.salaryMax());
        newJob.setSalaryCurrency(posting.salaryCurrency());
        newJob.setEmployerLogoUrl(posting.employerLogoUrl());
        newJob.setLastVerifiedAt(Instant.now());
        newJob.setJobStatus(evaluateStatus(newJob.getLastVerifiedAt(), newJob.getExpiresAt()));
        newJob.setPostedDate(posting.postedDate() != null ? posting.postedDate() : Instant.now());

        return jobRepository.save(newJob);
    }

    public String sanitizeUrl(String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        String cleaned = url.trim()
                .replaceAll("&amp;", "&")
                .replaceAll("[\r\n\t]", "");
        if (!cleaned.regionMatches(true, 0, "http://", 0, 7) &&
            !cleaned.regionMatches(true, 0, "https://", 0, 8)) {
            return null;
        }
        if (isGenericFallbackUrl(cleaned)) {
            return null;
        }
        return cleaned;
    }

    public boolean isGenericFallbackUrl(String url) {
        if (url == null) return true;
        String lower = url.trim().toLowerCase();
        return lower.equals("https://careeriq.com/jobs")
                || lower.equals("http://careeriq.com/jobs")
                || lower.equals("https://remotive.com")
                || lower.equals("http://remotive.com")
                || lower.equals("https://remotive.com/")
                || lower.equals("http://remotive.com/");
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
