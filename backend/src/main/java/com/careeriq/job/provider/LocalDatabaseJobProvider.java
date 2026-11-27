package com.careeriq.job.provider;

import com.careeriq.job.entity.Job;
import com.careeriq.job.repository.JobRepository;
import com.careeriq.job.repository.SavedJobRepository;
import com.careeriq.security.AuthService;
import com.careeriq.user.User;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Component
public class LocalDatabaseJobProvider implements JobProvider {

    private static final String PROVIDER_ID = "local";
    private static final String PROVIDER_NAME = "Local Database Jobs";

    private final JobRepository jobRepository;
    private final SavedJobRepository savedJobRepository;
    private final AuthService authService;

    public LocalDatabaseJobProvider(JobRepository jobRepository,
                                    SavedJobRepository savedJobRepository,
                                    AuthService authService) {
        this.jobRepository = jobRepository;
        this.savedJobRepository = savedJobRepository;
        this.authService = authService;
    }

    @Override
    public String getProviderId() {
        return PROVIDER_ID;
    }

    @Override
    public String getProviderName() {
        return PROVIDER_NAME;
    }

    @Override
    public boolean isConfigured() {
        return true;
    }

    @Override
    public JobProviderStatus getStatus() {
        long count = jobRepository.count();
        Instant now = Instant.now();
        return new JobProviderStatus(
                PROVIDER_ID,
                PROVIDER_NAME,
                true,
                "AVAILABLE",
                "Internal PostgreSQL repository (" + count + " accessible records).",
                false,
                List.of(),
                now,
                now,
                null,
                200,
                "NONE"
        );
    }

    @Override
    @Transactional(readOnly = true)
    public JobSearchResponse searchJobs(JobSearchCriteria criteria) {
        User user = null;
        try {
            user = authService.getRequiredCurrentUserEntity();
        } catch (Exception ignored) {}

        List<Job> matched;
        if (user != null) {
            matched = jobRepository.searchUserJobs(user.getId(), criteria.query(), criteria.workArrangement(), criteria.employmentType(), criteria.location(), criteria.experienceLevel());
        } else {
            matched = jobRepository.searchJobs(criteria.query(), criteria.workArrangement(), criteria.employmentType(), criteria.location(), criteria.experienceLevel());
        }

        Set<Long> savedIds = new HashSet<>();
        if (user != null) {
            savedIds = new HashSet<>(savedJobRepository.findJobIdsByUserId(user.getId()));
        }

        Set<Long> finalSavedIds = savedIds;
        List<JobPosting> list = matched.stream()
                .map(j -> mapToJobPosting(j, finalSavedIds.contains(j.getId())))
                .toList();

        int totalResults = list.size();
        int totalPages = (int) Math.ceil((double) totalResults / criteria.limit());
        if (totalPages == 0) totalPages = 1;

        int fromIndex = (criteria.page() - 1) * criteria.limit();
        List<JobPosting> paged = List.of();
        if (fromIndex < totalResults) {
            int toIndex = Math.min(fromIndex + criteria.limit(), totalResults);
            paged = list.subList(fromIndex, toIndex);
        }

        return new JobSearchResponse(
                paged,
                totalResults,
                criteria.page(),
                criteria.limit(),
                totalPages,
                PROVIDER_NAME,
                criteria.query(),
                false,
                Instant.now()
        );
    }

    @Override
    public Optional<JobPosting> getJobDetails(String externalJobId) {
        try {
            Long id = Long.parseLong(externalJobId);
            return jobRepository.findById(id).map(j -> mapToJobPosting(j, false));
        } catch (Exception e) {
            return jobRepository.findByCanonicalUrl(externalJobId).map(j -> mapToJobPosting(j, false));
        }
    }

    private JobPosting mapToJobPosting(Job j, boolean isSaved) {
        List<String> reqSkills = j.getRequiredSkills() != null
                ? Arrays.stream(j.getRequiredSkills().split("[,;\\n]")).map(String::trim).filter(s -> !s.isBlank()).toList()
                : List.of();
        List<String> prefSkills = j.getPreferredSkills() != null
                ? Arrays.stream(j.getPreferredSkills().split("[,;\\n]")).map(String::trim).filter(s -> !s.isBlank()).toList()
                : List.of();

        String appUrl = sanitizeUrl(j.getApplicationUrl());
        String canUrl = sanitizeUrl(j.getCanonicalUrl());
        if (canUrl == null) {
            canUrl = appUrl;
        }

        return new JobPosting(
                j.getId(),
                j.getExternalJobId() != null ? j.getExternalJobId() : String.valueOf(j.getId()),
                j.getProviderName() != null ? j.getProviderName() : "LOCAL",
                j.getTitle(),
                j.getCompany(),
                j.getLocation() != null ? j.getLocation() : "Remote / Hybrid",
                j.getWorkArrangement() != null ? j.getWorkArrangement() : "REMOTE",
                j.getEmploymentType() != null ? j.getEmploymentType() : "Full-time",
                j.getExperienceLevel() != null ? j.getExperienceLevel() : "Mid-Senior",
                j.getSalaryRange(),
                j.getSalaryMin(),
                j.getSalaryMax(),
                j.getSalaryCurrency() != null ? j.getSalaryCurrency() : "USD",
                j.getDescription(),
                reqSkills,
                prefSkills,
                appUrl,
                canUrl,
                j.getEmployerLogoUrl(),
                j.getPostedDate(),
                j.getExpiresAt(),
                j.getLastVerifiedAt() != null ? j.getLastVerifiedAt() : Instant.now(),
                j.getJobStatus() != null ? j.getJobStatus() : "ACTIVE",
                isSaved,
                false
        );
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
}
