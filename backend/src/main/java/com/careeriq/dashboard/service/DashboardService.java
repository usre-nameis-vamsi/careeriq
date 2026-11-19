package com.careeriq.dashboard.service;

import com.careeriq.application.entity.Application;
import com.careeriq.application.entity.ApplicationStage;
import com.careeriq.application.repository.ApplicationRepository;
import com.careeriq.dashboard.dto.DashboardAnalyticsDto;
import com.careeriq.dashboard.dto.DashboardSummaryDto;
import com.careeriq.dashboard.dto.RecentActivityDto;
import com.careeriq.interview.dto.InterviewProgressDto;
import com.careeriq.interview.service.InterviewService;
import com.careeriq.job.entity.SavedJob;
import com.careeriq.job.repository.JobRepository;
import com.careeriq.job.repository.SavedJobRepository;
import com.careeriq.match.entity.MatchAnalysis;
import com.careeriq.match.repository.MatchAnalysisRepository;
import com.careeriq.resume.entity.Resume;
import com.careeriq.resume.repository.ResumeRepository;
import com.careeriq.security.AuthService;
import com.careeriq.user.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class DashboardService {

    private final ResumeRepository resumeRepository;
    private final JobRepository jobRepository;
    private final SavedJobRepository savedJobRepository;
    private final ApplicationRepository applicationRepository;
    private final MatchAnalysisRepository matchAnalysisRepository;
    private final InterviewService interviewService;
    private final AuthService authService;

    public DashboardService(ResumeRepository resumeRepository,
                            JobRepository jobRepository,
                            SavedJobRepository savedJobRepository,
                            ApplicationRepository applicationRepository,
                            MatchAnalysisRepository matchAnalysisRepository,
                            InterviewService interviewService,
                            AuthService authService) {
        this.resumeRepository = resumeRepository;
        this.jobRepository = jobRepository;
        this.savedJobRepository = savedJobRepository;
        this.applicationRepository = applicationRepository;
        this.matchAnalysisRepository = matchAnalysisRepository;
        this.interviewService = interviewService;
        this.authService = authService;
    }

    @Transactional(readOnly = true)
    public DashboardSummaryDto getSummary() {
        User currentUser = authService.getRequiredCurrentUserEntity();
        Long userId = currentUser.getId();

        long resumes = resumeRepository.countByUserId(userId);
        long jobs = jobRepository.countAccessibleJobsForUser(userId);
        long savedJobsCount = savedJobRepository.countByUserId(userId);
        long applications = applicationRepository.countByUserId(userId);
        long activeApplications = applicationRepository.countActiveApplicationsForUser(userId);

        List<ApplicationStage> interviewStages = List.of(
                ApplicationStage.ASSESSMENT,
                ApplicationStage.TECHNICAL_INTERVIEW,
                ApplicationStage.HR_INTERVIEW
        );
        long interviewStageApplications = applicationRepository.countByUserIdAndCurrentStageIn(userId, interviewStages);
        long offerCount = applicationRepository.countByUserIdAndCurrentStageIn(userId, List.of(ApplicationStage.OFFER_RECEIVED));

        long analyses = matchAnalysisRepository.countByUserId(userId);

        Double avgScoreVal = matchAnalysisRepository.getAverageOverallScoreForUser(userId);
        double avgScore = avgScoreVal != null ? Math.round(avgScoreVal * 10.0) / 10.0 : 0.0;

        int prepPercent = 0;
        int completedQuestions = 0;
        int totalQuestions = 0;
        try {
            InterviewProgressDto progress = interviewService.getProgress();
            if (progress != null) {
                prepPercent = progress.getOverallPercentage();
                completedQuestions = (int) progress.getCompletedQuestions();
                totalQuestions = (int) progress.getTotalQuestions();
            }
        } catch (Exception ignored) {}

        Map<String, Long> stageCounts = new LinkedHashMap<>();
        for (ApplicationStage stage : ApplicationStage.values()) {
            stageCounts.put(stage.name(), 0L);
        }
        List<Object[]> dbStageCounts = applicationRepository.countApplicationsByStageForUser(userId);

        for (Object[] row : dbStageCounts) {
            ApplicationStage stage = (ApplicationStage) row[0];
            Long count = (Long) row[1];
            stageCounts.put(stage.name(), count);
        }

        return new DashboardSummaryDto(
                resumes,
                jobs,
                savedJobsCount,
                applications,
                activeApplications,
                interviewStageApplications,
                offerCount,
                analyses,
                avgScore,
                prepPercent,
                completedQuestions,
                totalQuestions,
                stageCounts
        );
    }

    @Transactional(readOnly = true)
    public DashboardAnalyticsDto getAnalytics() {
        DashboardSummaryDto summary = getSummary();
        User currentUser = authService.getRequiredCurrentUserEntity();
        Long userId = currentUser.getId();

        // ATS History
        List<MatchAnalysis> pastAnalyses = matchAnalysisRepository.findByUserIdOrderByCreatedAtDesc(userId)
                .stream().limit(6).toList();

        List<DashboardAnalyticsDto.AtsScoreTrendItem> atsHistory = new ArrayList<>();
        for (MatchAnalysis ma : pastAnalyses) {
            String title = ma.getJobTitle() != null ? ma.getJobTitle() : "Analysis";
            atsHistory.add(new DashboardAnalyticsDto.AtsScoreTrendItem(
                title.length() > 18 ? title.substring(0, 18) + "..." : title,
                ma.getOverallScore()
            ));
        }
        Collections.reverse(atsHistory);

        // Application trend
        List<DashboardAnalyticsDto.ApplicationMonthTrendItem> monthlyApps = List.of(
            new DashboardAnalyticsDto.ApplicationMonthTrendItem("Recent", summary.getTotalApplications())
        );

        Map<String, Integer> categoryCompletion = Collections.emptyMap();
        try {
            InterviewProgressDto progress = interviewService.getProgress();
            if (progress != null && progress.getCategoryPercentages() != null) {
                categoryCompletion = progress.getCategoryPercentages();
            }
        } catch (Exception ignored) {}

        return new DashboardAnalyticsDto(
            summary.getApplicationsByStage(),
            atsHistory,
            monthlyApps,
            categoryCompletion
        );
    }

    @Transactional(readOnly = true)
    public List<RecentActivityDto> getRecentActivities() {
        List<RecentActivityDto> list = new ArrayList<>();
        User currentUser = authService.getRequiredCurrentUserEntity();
        Long userId = currentUser.getId();

        // 1. Resumes
        try {
            List<Resume> resumes = resumeRepository.searchUserResumes(userId, null, null);
            if (resumes != null) {
                for (Resume r : resumes.stream()
                        .filter(r -> r.getCreatedAt() != null)
                        .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                        .limit(3).toList()) {
                    String cand = (r.getCandidateName() != null && !r.getCandidateName().isBlank()) ? r.getCandidateName() : "Candidate";
                    String role = (r.getTargetRole() != null && !r.getTargetRole().isBlank()) ? r.getTargetRole() : "General";
                    String title = (r.getTitle() != null && !r.getTitle().isBlank()) ? r.getTitle() : "Resume";
                    list.add(new RecentActivityDto(
                        "resume-" + r.getId(),
                        "RESUME",
                        "Uploaded: " + title,
                        cand + " (" + role + ")",
                        "/resumes",
                        r.getCreatedAt(),
                        "📄",
                        String.valueOf(r.getId())
                    ));
                }
            }
        } catch (Exception ignored) {}

        // 2. Applications
        try {
            List<Application> apps = applicationRepository.findByUserIdWithJobOrderByCreatedAtDesc(userId);
            if (apps != null) {
                for (Application a : apps.stream().limit(3).toList()) {
                    String role = a.getJobTitle();
                    if ((role == null || role.isBlank()) && a.getJob() != null) role = a.getJob().getTitle();
                    if (role == null || role.isBlank()) role = "Position";

                    String comp = a.getCompanyName();
                    if ((comp == null || comp.isBlank()) && a.getJob() != null) comp = a.getJob().getCompany();
                    if (comp == null || comp.isBlank()) comp = "Company";

                    String stageName = a.getCurrentStage() != null ? a.getCurrentStage().name() : "APPLIED";
                    Instant ts = a.getCreatedAt() != null ? a.getCreatedAt() : Instant.now();

                    list.add(new RecentActivityDto(
                        "app-" + a.getId(),
                        "APPLICATION",
                        "Applied: " + role,
                        comp + " — Stage: " + stageName,
                        "/applications",
                        ts,
                        "💼",
                        String.valueOf(a.getId())
                    ));
                }
            }
        } catch (Exception ignored) {}

        // 3. Match Analyses
        try {
            List<MatchAnalysis> analyses = matchAnalysisRepository.findByUserIdOrderByCreatedAtDesc(userId);
            if (analyses != null) {
                for (MatchAnalysis ma : analyses.stream().limit(3).toList()) {
                    String role = ma.getJobTitle() != null ? ma.getJobTitle() : "Job Description";
                    String comp = ma.getCompanyName() != null ? ma.getCompanyName() : "Job Description Analysis";
                    Instant ts = ma.getCreatedAt() != null ? ma.getCreatedAt() : Instant.now();

                    list.add(new RecentActivityDto(
                        "match-" + ma.getId(),
                        "MATCH",
                        "ATS Scored: " + role + " (" + ma.getOverallScore() + "%)",
                        comp,
                        "/match-analysis",
                        ts,
                        "🎯",
                        String.valueOf(ma.getId())
                    ));
                }
            }
        } catch (Exception ignored) {}

        // 4. Saved Jobs (Bookmarks)
        try {
            List<SavedJob> saved = savedJobRepository.findByUserIdWithJob(userId);
            if (saved != null) {
                for (SavedJob sj : saved.stream().limit(3).toList()) {
                    if (sj.getJob() != null) {
                        Instant ts = sj.getSavedAt() != null ? sj.getSavedAt() : Instant.now();
                        String loc = sj.getJob().getLocation() != null ? sj.getJob().getLocation() : "Remote";
                        list.add(new RecentActivityDto(
                            "saved-" + sj.getId(),
                            "SAVED_JOB",
                            "Bookmarked: " + sj.getJob().getTitle(),
                            sj.getJob().getCompany() + " (" + loc + ")",
                            "/jobs",
                            ts,
                            "⭐",
                            String.valueOf(sj.getJob().getId())
                        ));
                    }
                }
            }
        } catch (Exception ignored) {}

        list.sort(Comparator.comparing(RecentActivityDto::getTimestamp, Comparator.nullsLast(Comparator.reverseOrder())));
        return list.stream().limit(6).collect(Collectors.toList());
    }
}
