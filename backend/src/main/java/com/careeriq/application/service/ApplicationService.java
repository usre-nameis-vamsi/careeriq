package com.careeriq.application.service;

import com.careeriq.application.dto.*;
import com.careeriq.application.entity.Application;
import com.careeriq.application.entity.ApplicationHistory;
import com.careeriq.application.entity.ApplicationStage;
import com.careeriq.application.repository.ApplicationHistoryRepository;
import com.careeriq.application.repository.ApplicationRepository;
import com.careeriq.job.entity.Job;
import com.careeriq.job.repository.JobRepository;
import com.careeriq.resume.entity.Resume;
import com.careeriq.resume.exception.ResourceNotFoundException;
import com.careeriq.resume.repository.ResumeRepository;
import com.careeriq.security.AuthService;
import com.careeriq.user.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class ApplicationService {

    private final ApplicationRepository applicationRepository;
    private final ApplicationHistoryRepository historyRepository;
    private final JobRepository jobRepository;
    private final ResumeRepository resumeRepository;
    private final AuthService authService;

    public ApplicationService(ApplicationRepository applicationRepository,
                              ApplicationHistoryRepository historyRepository,
                              JobRepository jobRepository,
                              ResumeRepository resumeRepository,
                              AuthService authService) {
        this.applicationRepository = applicationRepository;
        this.historyRepository = historyRepository;
        this.jobRepository = jobRepository;
        this.resumeRepository = resumeRepository;
        this.authService = authService;
    }

    @Transactional(readOnly = true)
    public List<ApplicationDto> getApplications(String company, ApplicationStage stage) {
        User currentUser = authService.getRequiredCurrentUserEntity();
        List<Application> apps = applicationRepository.searchUserApplications(currentUser.getId(), company, stage);

        return apps.stream()
            .map(ApplicationDto::fromEntity)
            .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public ApplicationDto getApplicationById(Long id) {
        User currentUser = authService.getRequiredCurrentUserEntity();
        Application app = applicationRepository.findByIdAndUserId(id, currentUser.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Application not found with ID: " + id));
        return ApplicationDto.fromEntity(app);
    }

    @Transactional
    public ApplicationDto createApplication(ApplicationCreateRequest request) {
        User currentUser = authService.getRequiredCurrentUserEntity();
        Job job = null;
        if (request.getJobId() != null) {
            job = jobRepository.findAccessibleJobById(request.getJobId(), currentUser.getId()).orElse(null);
        }

        Resume resume = null;
        if (request.getResumeId() != null) {
            resume = resumeRepository.findByIdAndUserId(request.getResumeId(), currentUser.getId()).orElse(null);
        }

        ApplicationStage stage = request.getStage() != null ? request.getStage() : ApplicationStage.APPLIED;

        String resolvedCompany = request.getCompanyName();
        if ((resolvedCompany == null || resolvedCompany.isBlank()) && job != null) {
            resolvedCompany = job.getCompany();
        }
        if (resolvedCompany == null || resolvedCompany.isBlank()) {
            resolvedCompany = "Company not recorded";
        }

        String resolvedTitle = request.getJobTitle();
        if ((resolvedTitle == null || resolvedTitle.isBlank()) && job != null) {
            resolvedTitle = job.getTitle();
        }
        if (resolvedTitle == null || resolvedTitle.isBlank()) {
            resolvedTitle = "Role not recorded";
        }

        String resolvedUrl = sanitizeUrl(request.getJobUrl());
        if ((resolvedUrl == null || isGenericFallbackUrl(resolvedUrl)) && job != null) {
            String candidate = job.getApplicationUrl() != null ? job.getApplicationUrl() : job.getCanonicalUrl();
            resolvedUrl = sanitizeUrl(candidate);
        }
        if (isGenericFallbackUrl(resolvedUrl)) {
            resolvedUrl = null;
        }

        Application app = new Application(
            resolvedCompany,
            resolvedTitle,
            resolvedUrl,
            stage,
            request.getExpectedSalary(),
            request.getRecruiterContact(),
            request.getNotes(),
            request.getNextFollowUpDate()
        );
        app.setUser(currentUser);
        app.setJob(job);
        app.setResume(resume);

        app = applicationRepository.save(app);

        // Record initial stage in history
        ApplicationHistory initialHistory = new ApplicationHistory(
            app, null, stage.name(), "Application created in stage: " + stage.name()
        );
        historyRepository.save(initialHistory);

        return ApplicationDto.fromEntity(app);
    }

    @Transactional
    public ApplicationDto createOrUpdateApplicationForJob(Long jobId,
                                                          String companyName,
                                                          String jobTitle,
                                                          String jobUrl,
                                                          Long resumeId,
                                                          String expectedSalary,
                                                          String recruiterContact,
                                                          String notes) {
        User currentUser = authService.getRequiredCurrentUserEntity();
        Job job = null;
        if (jobId != null) {
            job = jobRepository.findAccessibleJobById(jobId, currentUser.getId()).orElse(null);
        }

        Resume resume = null;
        if (resumeId != null) {
            resume = resumeRepository.findByIdAndUserId(resumeId, currentUser.getId()).orElse(null);
        }

        String resolvedCompany = (companyName != null && !companyName.isBlank())
                ? companyName
                : (job != null && job.getCompany() != null ? job.getCompany() : "Company not recorded");

        String resolvedTitle = (jobTitle != null && !jobTitle.isBlank())
                ? jobTitle
                : (job != null && job.getTitle() != null ? job.getTitle() : "Role not recorded");

        String resolvedSalary = (expectedSalary != null && !expectedSalary.isBlank())
                ? expectedSalary
                : (job != null ? job.getSalaryRange() : null);

        String resolvedUrl = null;
        if (jobUrl != null && !jobUrl.isBlank() && !isGenericFallbackUrl(jobUrl)) {
            resolvedUrl = sanitizeUrl(jobUrl);
        }
        if (resolvedUrl == null && job != null) {
            String candidate = job.getApplicationUrl() != null ? job.getApplicationUrl() : job.getCanonicalUrl();
            if (candidate != null && !candidate.isBlank() && !isGenericFallbackUrl(candidate)) {
                resolvedUrl = sanitizeUrl(candidate);
            }
        }
        if (isGenericFallbackUrl(resolvedUrl)) {
            resolvedUrl = null;
        }

        // Check if application already exists by jobId or normalized jobUrl to prevent duplicate records
        Optional<Application> existing = Optional.empty();
        if (job != null && job.getId() != null) {
            existing = applicationRepository.findByUserIdAndJobId(currentUser.getId(), job.getId());
        }
        if (existing.isEmpty() && resolvedUrl != null && !resolvedUrl.isBlank()) {
            existing = applicationRepository.findByUserIdAndJobUrl(currentUser.getId(), resolvedUrl.trim());
        }

        if (existing.isPresent()) {
            Application app = existing.get();
            if ((app.getCompanyName() == null || app.getCompanyName().isBlank()) && !resolvedCompany.isBlank()) {
                app.setCompanyName(resolvedCompany);
            }
            if ((app.getJobTitle() == null || app.getJobTitle().isBlank()) && !resolvedTitle.isBlank()) {
                app.setJobTitle(resolvedTitle);
            }
            if (resume != null) {
                app.setResume(resume);
            }
            if (expectedSalary != null && !expectedSalary.isBlank()) {
                app.setExpectedSalary(expectedSalary);
            } else if (resolvedSalary != null && !resolvedSalary.isBlank() && (app.getExpectedSalary() == null || app.getExpectedSalary().isBlank())) {
                app.setExpectedSalary(resolvedSalary);
            }
            if (recruiterContact != null && !recruiterContact.isBlank()) {
                app.setRecruiterContact(recruiterContact);
            }
            if (notes != null && !notes.isBlank()) {
                app.setNotes(notes);
            }
            if (resolvedUrl != null && !resolvedUrl.isBlank() && !isGenericFallbackUrl(resolvedUrl)) {
                app.setJobUrl(resolvedUrl);
            }
            app = applicationRepository.save(app);
            return ApplicationDto.fromEntity(app);
        }

        // Create new application
        Application app = new Application(
            resolvedCompany,
            resolvedTitle,
            resolvedUrl,
            ApplicationStage.APPLIED,
            resolvedSalary,
            recruiterContact,
            notes,
            null
        );
        app.setUser(currentUser);
        app.setJob(job);
        app.setResume(resume);

        app = applicationRepository.save(app);

        ApplicationHistory initialHistory = new ApplicationHistory(
            app, null, ApplicationStage.APPLIED.name(), "Application created in stage: APPLIED"
        );
        historyRepository.save(initialHistory);

        return ApplicationDto.fromEntity(app);
    }

    @Transactional
    public ApplicationDto updateApplication(Long id, ApplicationUpdateRequest request) {
        User currentUser = authService.getRequiredCurrentUserEntity();
        Application app = applicationRepository.findByIdAndUserId(id, currentUser.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Application not found with ID: " + id));

        if (request.getJobId() != null) {
            jobRepository.findAccessibleJobById(request.getJobId(), currentUser.getId()).ifPresent(app::setJob);
        }
        if (request.getResumeId() != null) {
            resumeRepository.findByIdAndUserId(request.getResumeId(), currentUser.getId()).ifPresent(app::setResume);
        }

        app.setCompanyName(request.getCompanyName());
        app.setJobTitle(request.getJobTitle());
        app.setJobUrl(request.getJobUrl());
        app.setExpectedSalary(request.getExpectedSalary());
        app.setRecruiterContact(request.getRecruiterContact());
        app.setNotes(request.getNotes());
        app.setNextFollowUpDate(request.getNextFollowUpDate());

        if (request.getStage() != null && request.getStage() != app.getCurrentStage()) {
            ApplicationStage oldStage = app.getCurrentStage();
            app.setCurrentStage(request.getStage());

            ApplicationHistory historyEntry = new ApplicationHistory(
                app, oldStage.name(), request.getStage().name(), "Stage updated to: " + request.getStage().name()
            );
            historyRepository.save(historyEntry);
        }

        app = applicationRepository.save(app);
        return ApplicationDto.fromEntity(app);
    }

    @Transactional
    public ApplicationDto updateStage(Long id, StageUpdateRequest request) {
        User currentUser = authService.getRequiredCurrentUserEntity();
        Application app = applicationRepository.findByIdAndUserId(id, currentUser.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Application not found with ID: " + id));

        ApplicationStage oldStage = app.getCurrentStage();
        app.setCurrentStage(request.getStage());

        String note = request.getNote() != null && !request.getNote().isBlank()
            ? request.getNote()
            : "Stage transitioned from " + oldStage.name() + " to " + request.getStage().name();

        ApplicationHistory historyEntry = new ApplicationHistory(
            app, oldStage.name(), request.getStage().name(), note
        );
        historyRepository.save(historyEntry);

        app = applicationRepository.save(app);
        return ApplicationDto.fromEntity(app);
    }

    @Transactional
    public void deleteApplication(Long id) {
        User currentUser = authService.getRequiredCurrentUserEntity();
        Application app = applicationRepository.findByIdAndUserId(id, currentUser.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Application not found with ID: " + id));
        applicationRepository.delete(app);
    }

    @Transactional(readOnly = true)
    public List<ApplicationHistoryDto> getApplicationHistory(Long applicationId) {
        User currentUser = authService.getRequiredCurrentUserEntity();
        Application app = applicationRepository.findByIdAndUserId(applicationId, currentUser.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Application not found with ID: " + applicationId));

        List<ApplicationHistory> history = historyRepository.findByApplicationIdOrderByCreatedAtDesc(applicationId);
        return history.stream()
            .map(ApplicationHistoryDto::fromEntity)
            .collect(Collectors.toList());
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
                || lower.equals("http://remotive.com/")
                || lower.equals("https://api.adzuna.com")
                || lower.equals("https://www.adzuna.in")
                || lower.equals("https://www.adzuna.in/")
                || lower.equals("https://www.adzuna.com")
                || lower.equals("https://www.adzuna.com/");
    }
}
