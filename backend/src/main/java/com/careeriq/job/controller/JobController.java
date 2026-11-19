package com.careeriq.job.controller;

import com.careeriq.application.dto.ApplicationCreateRequest;
import com.careeriq.application.dto.ApplicationDto;
import com.careeriq.application.entity.ApplicationStage;
import com.careeriq.application.service.ApplicationService;
import com.careeriq.job.dto.*;
import com.careeriq.job.entity.Job;
import com.careeriq.job.entity.JobSearchHistory;
import com.careeriq.job.intelligence.*;
import com.careeriq.job.provider.*;
import com.careeriq.job.service.JobFreshnessService;
import com.careeriq.job.service.JobSearchHistoryService;
import com.careeriq.job.service.JobService;
import com.careeriq.security.AuthService;
import com.careeriq.user.User;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;

@RestController
@RequestMapping("/api/jobs")
public class JobController {

    private static final Logger log = LoggerFactory.getLogger(JobController.class);

    private final JobService jobService;
    private final JobProviderRegistry providerRegistry;
    private final JobFreshnessService freshnessService;
    private final JobDescriptionParserService parserService;
    private final JobMatchingService matchingService;
    private final JobRecommendationService recommendationService;
    private final JobMarketAnalyticsService analyticsService;
    private final ApplicationService applicationService;
    private final JobSearchHistoryService searchHistoryService;
    private final AuthService authService;

    public JobController(
            JobService jobService,
            JobProviderRegistry providerRegistry,
            JobFreshnessService freshnessService,
            JobDescriptionParserService parserService,
            JobMatchingService matchingService,
            JobRecommendationService recommendationService,
            JobMarketAnalyticsService analyticsService,
            ApplicationService applicationService,
            JobSearchHistoryService searchHistoryService,
            AuthService authService) {
        this.jobService = jobService;
        this.providerRegistry = providerRegistry;
        this.freshnessService = freshnessService;
        this.parserService = parserService;
        this.matchingService = matchingService;
        this.recommendationService = recommendationService;
        this.analyticsService = analyticsService;
        this.applicationService = applicationService;
        this.searchHistoryService = searchHistoryService;
        this.authService = authService;
    }

    // =========================================================================
    // 1. LIVE JOB DISCOVERY & SEARCH
    // =========================================================================

    @GetMapping("/search")
    public ResponseEntity<JobSearchResponse> searchJobs(
            @RequestParam(required = false) String query,
            @RequestParam(required = false, defaultValue = "India") String location,
            @RequestParam(required = false, defaultValue = "in") String country,
            @RequestParam(required = false) String workArrangement,
            @RequestParam(required = false) String employmentType,
            @RequestParam(required = false) String experienceLevel,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "15") Integer limit,
            @RequestParam(defaultValue = "all") String provider) {

        String resolvedLocation = (location != null && !location.isBlank()) ? location.trim() : "India";
        String resolvedCountry = (country != null && !country.isBlank()) ? country.trim() : "in";

        JobSearchCriteria criteria = new JobSearchCriteria(
                query, resolvedLocation, resolvedCountry, workArrangement, employmentType, experienceLevel, page, limit, provider
        );

        JobSearchResponse response = providerRegistry.search(criteria);

        User currentUser = authService.getCurrentUserEntity();
        if (currentUser != null && response.jobs() != null && !response.jobs().isEmpty()) {
            try {
                List<JobDto> savedJobs = jobService.getSavedJobs();
                if (savedJobs != null && !savedJobs.isEmpty()) {
                    Set<Long> savedIds = new HashSet<>();
                    Set<String> savedKeys = new HashSet<>();
                    for (JobDto sj : savedJobs) {
                        if (sj.getId() != null) savedIds.add(sj.getId());
                        if (sj.getCompany() != null && sj.getTitle() != null) {
                            savedKeys.add((sj.getCompany().trim() + "|" + sj.getTitle().trim()).toLowerCase());
                        }
                    }

                    List<JobPosting> updatedResults = response.jobs().stream().map(p -> {
                        boolean isSaved = (p.id() != null && savedIds.contains(p.id()))
                                || (p.company() != null && p.title() != null && savedKeys.contains((p.company().trim() + "|" + p.title().trim()).toLowerCase()));
                        return isSaved ? p.withSaved(true, p.id()) : p;
                    }).toList();

                    response = new JobSearchResponse(
                            updatedResults,
                            response.totalResults(),
                            response.page(),
                            response.limit(),
                            response.totalPages(),
                            response.providerAttribution(),
                            response.query(),
                            response.isLiveFeed(),
                            response.lastVerifiedAt()
                    );
                }
            } catch (Exception e) {
                log.warn("Non-critical failure decorating search results with saved status: {}", e.getMessage());
            }
        }

        // Record search history ONLY for genuine user-initiated searches via searchJobs()
        if (query != null && !query.isBlank()) {
            try {
                if (currentUser != null) {
                    searchHistoryService.recordSearch(
                            currentUser.getId(),
                            query,
                            location,
                            workArrangement,
                            experienceLevel,
                            provider,
                            response.totalResults()
                    );
                }
            } catch (Exception e) {
                // Non-critical: failure to record history must never fail job discovery
                log.warn("Non-critical failure recording search history for query '{}': {}", query, e.getMessage());
            }
        }

        return ResponseEntity.ok(response);
    }

    @GetMapping("/providers/status")
    public ResponseEntity<List<JobProviderStatus>> getProvidersStatus() {
        List<JobProviderStatus> statuses = providerRegistry.getProvidersStatus();
        return ResponseEntity.ok(statuses);
    }

    // =========================================================================
    // 2. AI JOB DESCRIPTION INTELLIGENCE & REQUIREMENT EXTRACTION
    // =========================================================================

    @PostMapping("/{id}/analyze")
    public ResponseEntity<ParsedJobDescriptionDto> analyzeJob(@PathVariable Long id) {
        JobDto job = jobService.getJobById(id);
        ParsedJobDescriptionDto parsed = parserService.parseJobDescription(
                job.getTitle(), job.getCompany(), job.getDescription()
        );
        return ResponseEntity.ok(parsed);
    }

    @PostMapping("/parse-description")
    public ResponseEntity<ParsedJobDescriptionDto> parseRawDescription(
            @RequestBody Map<String, String> body) {
        String title = body.getOrDefault("title", "Target Role");
        String company = body.getOrDefault("company", "Target Employer");
        String description = body.getOrDefault("description", "");
        ParsedJobDescriptionDto parsed = parserService.parseJobDescription(title, company, description);
        return ResponseEntity.ok(parsed);
    }

    // =========================================================================
    // 3. INTELLIGENT RESUME-TO-JOB MATCHING
    // =========================================================================

    @PostMapping("/{id}/match-resume")
    public ResponseEntity<JobMatchAnalysisResultDto> matchResumeWithJob(
            @PathVariable Long id,
            @RequestParam Long resumeId) {
        JobMatchAnalysisResultDto result = matchingService.matchResumeWithJob(resumeId, id);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/match-description")
    public ResponseEntity<JobMatchAnalysisResultDto> matchResumeWithDescription(
            @Valid @RequestBody MatchDescriptionRequest request) {
        JobMatchAnalysisResultDto result = matchingService.matchResumeWithDescription(
                request.resumeId(), request.targetTitle(), request.company(), request.description()
        );
        return ResponseEntity.ok(result);
    }

    @GetMapping("/matches/history")
    public ResponseEntity<List<JobMatchAnalysisResultDto>> getMatchHistory(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int limit) {
        List<JobMatchAnalysisResultDto> history = matchingService.getMatchHistory(page, limit);
        return ResponseEntity.ok(history);
    }

    // =========================================================================
    // 4. SMART JOB RECOMMENDATIONS
    // =========================================================================

    @GetMapping("/recommendations")
    public ResponseEntity<List<JobRecommendationDto>> getRecommendations(
            @RequestParam(required = false) Long resumeId,
            @RequestParam(defaultValue = "15") Integer limit) {
        List<JobRecommendationDto> recommendations = recommendationService.getRecommendations(resumeId, limit);
        return ResponseEntity.ok(recommendations);
    }

    // =========================================================================
    // 5. LIVE SKILL DEMAND & MARKET ANALYTICS
    // =========================================================================

    @GetMapping("/market/overview")
    public ResponseEntity<MarketOverviewDto> getMarketOverview() {
        MarketOverviewDto overview = analyticsService.getMarketOverview();
        return ResponseEntity.ok(overview);
    }

    @GetMapping("/market/skills")
    public ResponseEntity<List<SkillDemandItemDto>> getMarketSkills() {
        List<SkillDemandItemDto> skills = analyticsService.getTopSkills();
        return ResponseEntity.ok(skills);
    }

    @GetMapping("/market/refresh-status")
    public ResponseEntity<Map<String, Object>> getMarketRefreshStatus() {
        MarketOverviewDto overview = analyticsService.getMarketOverview();
        return ResponseEntity.ok(Map.of(
                "lastRefreshedAt", overview.lastRefreshedAt(),
                "sampleSize", overview.sampleSize(),
                "providerSources", overview.providerSources()
        ));
    }

    // =========================================================================
    // 6. APPLICATION PIPELINE INTEGRATION
    // =========================================================================

    @PostMapping("/{id}/apply")
    public ResponseEntity<ApplicationDto> applyForJob(
            @PathVariable Long id,
            @RequestBody(required = false) JobApplyRequest request) {

        JobDto job = jobService.getJobById(id);

        Long resumeId = request != null ? request.resumeId() : null;
        String expectedSalary = (request != null && request.expectedSalary() != null)
                ? request.expectedSalary()
                : job.getSalaryRange();
        String recruiterContact = request != null ? request.recruiterContact() : null;
        String notes = (request != null && request.notes() != null)
                ? request.notes()
                : "Applied directly via CareerIQ Job Intelligence feed.";

        String rawUrl = job.getApplicationUrl() != null ? job.getApplicationUrl() : job.getCanonicalUrl();
        String applicationUrl = resolveSafeUrl(rawUrl, null);

        ApplicationDto createdApp = applicationService.createOrUpdateApplicationForJob(
                id,
                job.getCompany(),
                job.getTitle(),
                applicationUrl,
                resumeId,
                expectedSalary,
                recruiterContact,
                notes
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(createdApp);
    }

    @PostMapping("/apply-posting")
    public ResponseEntity<ApplicationDto> applyForPosting(@Valid @RequestBody JobPostingApplyRequest request) {
        JobPosting posting = request.posting();
        Job job = freshnessService.syncOrPersist(posting);

        String candidateUrl = posting.applicationUrl();
        if (candidateUrl == null || candidateUrl.isBlank()) {
            candidateUrl = posting.canonicalUrl();
        }
        if (candidateUrl == null || candidateUrl.isBlank()) {
            candidateUrl = job.getApplicationUrl() != null ? job.getApplicationUrl() : job.getCanonicalUrl();
        }
        String applicationUrl = resolveSafeUrl(candidateUrl, null);

        String expectedSalary = request.expectedSalary() != null && !request.expectedSalary().isBlank()
                ? request.expectedSalary()
                : job.getSalaryRange();

        String notes = request.notes() != null && !request.notes().isBlank()
                ? request.notes()
                : "Applied directly via CareerIQ Job Intelligence feed.";

        ApplicationDto dto = applicationService.createOrUpdateApplicationForJob(
                job.getId(),
                job.getCompany(),
                job.getTitle(),
                applicationUrl,
                request.resumeId(),
                expectedSalary,
                request.recruiterContact(),
                notes
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(dto);
    }

    public String resolveSafeUrl(String url, String fallback) {
        if (url != null && !url.isBlank()) {
            String trimmed = url.trim().replaceAll("&amp;", "&");
            if ((trimmed.regionMatches(true, 0, "http://", 0, 7) || trimmed.regionMatches(true, 0, "https://", 0, 8))
                    && !isGenericFallbackUrl(trimmed)) {
                return trimmed;
            }
        }
        if (fallback != null && !fallback.isBlank()) {
            String trimmed = fallback.trim().replaceAll("&amp;", "&");
            if ((trimmed.regionMatches(true, 0, "http://", 0, 7) || trimmed.regionMatches(true, 0, "https://", 0, 8))
                    && !isGenericFallbackUrl(trimmed)) {
                return trimmed;
            }
        }
        return null;
    }

    public boolean isGenericFallbackUrl(String url) {
        if (url == null) return true;
        String lower = url.trim().toLowerCase();
        return lower.equals("https://careeriq.com/jobs")
                || lower.equals("http://careeriq.com/jobs")
                || lower.equals("https://remotive.com")
                || lower.equals("http://remotive.com")
                || lower.equals("https://remotive.com/")
                || lower.equals("http://remotive.com/")
                || lower.equals("https://api.adzuna.com")
                || lower.equals("https://www.adzuna.in")
                || lower.equals("https://www.adzuna.in/")
                || lower.equals("https://www.adzuna.com")
                || lower.equals("https://www.adzuna.com/");
    }

    // =========================================================================
    // 7. SAVED JOBS & SEARCH HISTORY
    // =========================================================================

    @PostMapping("/save-posting")
    public ResponseEntity<Map<String, Object>> savePosting(@RequestBody JobPosting posting) {
        Job persistentJob = freshnessService.syncOrPersist(posting);
        boolean saved = jobService.toggleSaveJob(persistentJob.getId());
        return ResponseEntity.ok(Map.of(
                "saved", saved,
                "jobId", persistentJob.getId(),
                "message", saved ? "Job bookmarked successfully." : "Job removed from bookmarks."
        ));
    }

    @PostMapping("/{id}/save")
    public ResponseEntity<Map<String, Object>> saveJob(@PathVariable Long id) {
        jobService.saveJob(id);
        return ResponseEntity.ok(Map.of("saved", true, "message", "Job bookmarked successfully."));
    }

    @DeleteMapping("/{id}/save")
    public ResponseEntity<Map<String, Object>> unsaveJob(@PathVariable Long id) {
        jobService.unsaveJob(id);
        return ResponseEntity.ok(Map.of("saved", false, "message", "Job removed from bookmarks."));
    }

    @PostMapping("/{id}/toggle-save")
    public ResponseEntity<Map<String, Object>> toggleSaveJob(@PathVariable Long id) {
        boolean saved = jobService.toggleSaveJob(id);
        return ResponseEntity.ok(Map.of("saved", saved));
    }

    @GetMapping("/saved")
    public ResponseEntity<List<JobDto>> getSavedJobs() {
        List<JobDto> savedJobs = jobService.getSavedJobs();
        return ResponseEntity.ok(savedJobs);
    }

    @GetMapping("/search/history")
    public ResponseEntity<List<JobSearchHistory>> getSearchHistory(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int limit) {
        User user = authService.getRequiredCurrentUserEntity();
        List<JobSearchHistory> history = searchHistoryService.getSearchHistory(
                user.getId(), PageRequest.of(page, limit)
        );
        return ResponseEntity.ok(history);
    }

    // =========================================================================
    // 8. CORE CRUD (PRESERVED)
    // =========================================================================

    @GetMapping
    public ResponseEntity<List<JobDto>> getJobs(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String employmentType,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String experienceLevel) {
        List<JobDto> jobs = jobService.getJobs(query, employmentType, location, experienceLevel);
        return ResponseEntity.ok(jobs);
    }

    @GetMapping("/{id}")
    public ResponseEntity<JobDto> getJobById(@PathVariable Long id) {
        JobDto job = jobService.getJobById(id);
        return ResponseEntity.ok(job);
    }

    @PostMapping
    public ResponseEntity<JobDto> createJob(@Valid @RequestBody JobCreateRequest request) {
        JobDto created = jobService.createJob(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<JobDto> updateJob(@PathVariable Long id, @Valid @RequestBody JobUpdateRequest request) {
        JobDto updated = jobService.updateJob(id, request);
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteJob(@PathVariable Long id) {
        jobService.deleteJob(id);
        return ResponseEntity.noContent().build();
    }
}
