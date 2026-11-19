package com.careeriq.match.service;

import com.careeriq.job.entity.Job;
import com.careeriq.job.repository.JobRepository;
import com.careeriq.match.dto.MatchAnalysisRequest;
import com.careeriq.match.dto.MatchAnalysisResponse;
import com.careeriq.match.entity.MatchAnalysis;
import com.careeriq.match.repository.MatchAnalysisRepository;
import com.careeriq.resume.entity.Resume;
import com.careeriq.resume.exception.ResourceNotFoundException;
import com.careeriq.resume.repository.ResumeRepository;
import com.careeriq.security.AuthService;
import com.careeriq.user.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class MatchAnalysisService {

    private final MatchAnalysisRepository matchAnalysisRepository;
    private final ResumeRepository resumeRepository;
    private final JobRepository jobRepository;
    private final AtsScoringEngine atsScoringEngine;
    private final AuthService authService;

    public MatchAnalysisService(MatchAnalysisRepository matchAnalysisRepository,
                                ResumeRepository resumeRepository,
                                JobRepository jobRepository,
                                AtsScoringEngine atsScoringEngine,
                                AuthService authService) {
        this.matchAnalysisRepository = matchAnalysisRepository;
        this.resumeRepository = resumeRepository;
        this.jobRepository = jobRepository;
        this.atsScoringEngine = atsScoringEngine;
        this.authService = authService;
    }

    @Transactional
    public MatchAnalysisResponse runAnalysis(MatchAnalysisRequest request) {
        User currentUser = authService.getRequiredCurrentUserEntity();

        Resume resume = null;
        if (request.getResumeId() != null) {
            resume = resumeRepository.findByIdAndUserId(request.getResumeId(), currentUser.getId()).orElse(null);
        }

        Job job = null;
        if (request.getJobId() != null) {
            job = jobRepository.findAccessibleJobById(request.getJobId(), currentUser.getId()).orElse(null);
        }

        String jobTitle = request.getJobTitle();
        if ((jobTitle == null || jobTitle.isBlank()) && job != null) {
            jobTitle = job.getTitle();
        }
        if (jobTitle == null || jobTitle.isBlank()) {
            jobTitle = "Target Software Role";
        }

        String companyName = request.getCompanyName();
        if ((companyName == null || companyName.isBlank()) && job != null) {
            companyName = job.getCompany();
        }

        String jobDescription = request.getJobDescription();
        if ((jobDescription == null || jobDescription.isBlank()) && job != null) {
            jobDescription = job.getDescription();
        }
        if (jobDescription == null || jobDescription.isBlank()) {
            throw new IllegalArgumentException("Job description is required for match analysis.");
        }

        String resumeContent = request.getResumeContent();
        if ((resumeContent == null || resumeContent.isBlank()) && resume != null) {
            resumeContent = resume.getExtractedText() != null && !resume.getExtractedText().isBlank()
                ? resume.getExtractedText()
                : (resume.getSkills() + " " + (resume.getSummary() != null ? resume.getSummary() : ""));
        }
        if (resumeContent == null || resumeContent.isBlank()) {
            throw new IllegalArgumentException("Resume content is required for match analysis.");
        }

        AtsScoringEngine.AnalysisResult result = atsScoringEngine.analyze(jobDescription, resumeContent);

        MatchAnalysis analysis = new MatchAnalysis();
        analysis.setUser(currentUser);
        analysis.setResume(resume);
        analysis.setJob(job);
        analysis.setJobTitle(jobTitle);
        analysis.setCompanyName(companyName);
        analysis.setJobDescription(jobDescription);
        analysis.setResumeContent(resumeContent);
        analysis.setOverallScore(result.overallScore());
        analysis.setTechnicalScore(result.technicalScore());
        analysis.setKeywordScore(result.keywordScore());
        analysis.setExperienceScore(result.experienceScore());
        analysis.setMatchedSkills(String.join(" || ", result.matchedSkills()));
        analysis.setMissingSkills(String.join(" || ", result.missingSkills()));
        analysis.setMissingKeywords(String.join(" || ", result.missingKeywords()));
        analysis.setStrengths(String.join(" || ", result.strengths()));
        analysis.setWeaknesses(String.join(" || ", result.weaknesses()));
        analysis.setRecommendations(String.join(" || ", result.recommendations()));
        analysis.setSuggestedBullets(String.join(" || ", result.suggestedBullets()));

        analysis = matchAnalysisRepository.save(analysis);

        return MatchAnalysisResponse.fromEntity(analysis);
    }

    @Transactional(readOnly = true)
    public List<MatchAnalysisResponse> getAllAnalyses() {
        User currentUser = authService.getRequiredCurrentUserEntity();
        List<MatchAnalysis> list = matchAnalysisRepository.findByUserIdOrderByCreatedAtDesc(currentUser.getId());

        return list.stream()
            .map(MatchAnalysisResponse::fromEntity)
            .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public MatchAnalysisResponse getAnalysisById(Long id) {
        User currentUser = authService.getRequiredCurrentUserEntity();
        MatchAnalysis analysis = matchAnalysisRepository.findByIdAndUserId(id, currentUser.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Match analysis not found with ID: " + id));
        return MatchAnalysisResponse.fromEntity(analysis);
    }

    @Transactional
    public void deleteAnalysis(Long id) {
        User currentUser = authService.getRequiredCurrentUserEntity();
        MatchAnalysis analysis = matchAnalysisRepository.findByIdAndUserId(id, currentUser.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Match analysis not found with ID: " + id));
        matchAnalysisRepository.delete(analysis);
    }
}
