package com.careeriq.match.dto;

import com.careeriq.match.entity.MatchAnalysis;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

public class MatchAnalysisResponse {

    private Long id;
    private Long resumeId;
    private Long jobId;
    private String jobTitle;
    private String companyName;
    private String jobDescription;
    private String resumeContent;
    private int overallScore;
    private int technicalScore;
    private int keywordScore;
    private int experienceScore;
    private List<String> matchedSkills;
    private List<String> missingSkills;
    private List<String> missingKeywords;
    private List<String> strengths;
    private List<String> weaknesses;
    private List<String> recommendations;
    private List<String> suggestedBullets;
    private Instant createdAt;

    public MatchAnalysisResponse() {
    }

    public static MatchAnalysisResponse fromEntity(MatchAnalysis entity) {
        MatchAnalysisResponse res = new MatchAnalysisResponse();
        res.setId(entity.getId());
        res.setResumeId(entity.getResume() != null ? entity.getResume().getId() : null);
        res.setJobId(entity.getJob() != null ? entity.getJob().getId() : null);
        res.setJobTitle(entity.getJobTitle());
        res.setCompanyName(entity.getCompanyName());
        res.setJobDescription(entity.getJobDescription());
        res.setResumeContent(entity.getResumeContent());
        res.setOverallScore(entity.getOverallScore());
        res.setTechnicalScore(entity.getTechnicalScore());
        res.setKeywordScore(entity.getKeywordScore());
        res.setExperienceScore(entity.getExperienceScore());
        res.setMatchedSkills(splitString(entity.getMatchedSkills()));
        res.setMissingSkills(splitString(entity.getMissingSkills()));
        res.setMissingKeywords(splitString(entity.getMissingKeywords()));
        res.setStrengths(splitString(entity.getStrengths()));
        res.setWeaknesses(splitString(entity.getWeaknesses()));
        res.setRecommendations(splitString(entity.getRecommendations()));
        res.setSuggestedBullets(splitString(entity.getSuggestedBullets()));
        res.setCreatedAt(entity.getCreatedAt());
        return res;
    }

    private static List<String> splitString(String str) {
        if (str == null || str.isBlank()) {
            return Collections.emptyList();
        }
        return Arrays.stream(str.split("\\s*\\|\\|\\s*|\\s*,\\s*"))
            .map(String::trim)
            .filter(s -> !s.isEmpty())
            .collect(Collectors.toList());
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getResumeId() {
        return resumeId;
    }

    public void setResumeId(Long resumeId) {
        this.resumeId = resumeId;
    }

    public Long getJobId() {
        return jobId;
    }

    public void setJobId(Long jobId) {
        this.jobId = jobId;
    }

    public String getJobTitle() {
        return jobTitle;
    }

    public void setJobTitle(String jobTitle) {
        this.jobTitle = jobTitle;
    }

    public String getCompanyName() {
        return companyName;
    }

    public void setCompanyName(String companyName) {
        this.companyName = companyName;
    }

    public String getJobDescription() {
        return jobDescription;
    }

    public void setJobDescription(String jobDescription) {
        this.jobDescription = jobDescription;
    }

    public String getResumeContent() {
        return resumeContent;
    }

    public void setResumeContent(String resumeContent) {
        this.resumeContent = resumeContent;
    }

    public int getOverallScore() {
        return overallScore;
    }

    public void setOverallScore(int overallScore) {
        this.overallScore = overallScore;
    }

    public int getTechnicalScore() {
        return technicalScore;
    }

    public void setTechnicalScore(int technicalScore) {
        this.technicalScore = technicalScore;
    }

    public int getKeywordScore() {
        return keywordScore;
    }

    public void setKeywordScore(int keywordScore) {
        this.keywordScore = keywordScore;
    }

    public int getExperienceScore() {
        return experienceScore;
    }

    public void setExperienceScore(int experienceScore) {
        this.experienceScore = experienceScore;
    }

    public List<String> getMatchedSkills() {
        return matchedSkills;
    }

    public void setMatchedSkills(List<String> matchedSkills) {
        this.matchedSkills = matchedSkills;
    }

    public List<String> getMissingSkills() {
        return missingSkills;
    }

    public void setMissingSkills(List<String> missingSkills) {
        this.missingSkills = missingSkills;
    }

    public List<String> getMissingKeywords() {
        return missingKeywords;
    }

    public void setMissingKeywords(List<String> missingKeywords) {
        this.missingKeywords = missingKeywords;
    }

    public List<String> getStrengths() {
        return strengths;
    }

    public void setStrengths(List<String> strengths) {
        this.strengths = strengths;
    }

    public List<String> getWeaknesses() {
        return weaknesses;
    }

    public void setWeaknesses(List<String> weaknesses) {
        this.weaknesses = weaknesses;
    }

    public List<String> getRecommendations() {
        return recommendations;
    }

    public void setRecommendations(List<String> recommendations) {
        this.recommendations = recommendations;
    }

    public List<String> getSuggestedBullets() {
        return suggestedBullets;
    }

    public void setSuggestedBullets(List<String> suggestedBullets) {
        this.suggestedBullets = suggestedBullets;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
