package com.careeriq.dashboard.dto;

import java.util.Map;

public class DashboardSummaryDto {

    private long totalResumes;
    private long totalJobs;
    private long savedJobsCount;
    private long totalApplications;
    private long activeApplications;
    private long interviewStageApplications;
    private long offerCount;
    private long totalMatchAnalyses;
    private double averageMatchScore;
    private double averageAtsScore;
    private int interviewPrepPercent;
    private int interviewCompletionRate;
    private int interviewQuestionsCompleted;
    private int totalInterviewQuestions;
    private Map<String, Long> applicationsByStage;

    public DashboardSummaryDto() {
    }

    public DashboardSummaryDto(long totalResumes, long totalJobs, long savedJobsCount,
                               long totalApplications, long activeApplications,
                               long interviewStageApplications, long offerCount,
                               long totalMatchAnalyses, double averageMatchScore,
                               int interviewPrepPercent, int interviewQuestionsCompleted,
                               int totalInterviewQuestions, Map<String, Long> applicationsByStage) {
        this.totalResumes = totalResumes;
        this.totalJobs = totalJobs;
        this.savedJobsCount = savedJobsCount;
        this.totalApplications = totalApplications;
        this.activeApplications = activeApplications;
        this.interviewStageApplications = interviewStageApplications;
        this.offerCount = offerCount;
        this.totalMatchAnalyses = totalMatchAnalyses;
        this.averageMatchScore = averageMatchScore;
        this.averageAtsScore = averageMatchScore;
        this.interviewPrepPercent = interviewPrepPercent;
        this.interviewCompletionRate = interviewPrepPercent;
        this.interviewQuestionsCompleted = interviewQuestionsCompleted;
        this.totalInterviewQuestions = totalInterviewQuestions;
        this.applicationsByStage = applicationsByStage;
    }

    // Backwards-compatible constructor
    public DashboardSummaryDto(long totalResumes, long totalJobs, long totalApplications,
                               long totalMatchAnalyses, double averageMatchScore,
                               int interviewPrepPercent, Map<String, Long> applicationsByStage) {
        this(totalResumes, totalJobs, 0L, totalApplications, totalApplications, 0L, 0L,
             totalMatchAnalyses, averageMatchScore, interviewPrepPercent, 0, 0, applicationsByStage);
    }

    public long getTotalResumes() {
        return totalResumes;
    }

    public void setTotalResumes(long totalResumes) {
        this.totalResumes = totalResumes;
    }

    public long getTotalJobs() {
        return totalJobs;
    }

    public void setTotalJobs(long totalJobs) {
        this.totalJobs = totalJobs;
    }

    public long getSavedJobsCount() {
        return savedJobsCount;
    }

    public void setSavedJobsCount(long savedJobsCount) {
        this.savedJobsCount = savedJobsCount;
    }

    public long getTotalApplications() {
        return totalApplications;
    }

    public void setTotalApplications(long totalApplications) {
        this.totalApplications = totalApplications;
    }

    public long getActiveApplications() {
        return activeApplications;
    }

    public void setActiveApplications(long activeApplications) {
        this.activeApplications = activeApplications;
    }

    public long getInterviewStageApplications() {
        return interviewStageApplications;
    }

    public void setInterviewStageApplications(long interviewStageApplications) {
        this.interviewStageApplications = interviewStageApplications;
    }

    public long getOfferCount() {
        return offerCount;
    }

    public void setOfferCount(long offerCount) {
        this.offerCount = offerCount;
    }

    public long getTotalMatchAnalyses() {
        return totalMatchAnalyses;
    }

    public void setTotalMatchAnalyses(long totalMatchAnalyses) {
        this.totalMatchAnalyses = totalMatchAnalyses;
    }

    public double getAverageMatchScore() {
        return averageMatchScore;
    }

    public void setAverageMatchScore(double averageMatchScore) {
        this.averageMatchScore = averageMatchScore;
        this.averageAtsScore = averageMatchScore;
    }

    public double getAverageAtsScore() {
        return averageAtsScore > 0 ? averageAtsScore : averageMatchScore;
    }

    public void setAverageAtsScore(double averageAtsScore) {
        this.averageAtsScore = averageAtsScore;
        this.averageMatchScore = averageAtsScore;
    }

    public int getInterviewPrepPercent() {
        return interviewPrepPercent;
    }

    public void setInterviewPrepPercent(int interviewPrepPercent) {
        this.interviewPrepPercent = interviewPrepPercent;
        this.interviewCompletionRate = interviewPrepPercent;
    }

    public int getInterviewCompletionRate() {
        return interviewCompletionRate > 0 ? interviewCompletionRate : interviewPrepPercent;
    }

    public void setInterviewCompletionRate(int interviewCompletionRate) {
        this.interviewCompletionRate = interviewCompletionRate;
        this.interviewPrepPercent = interviewCompletionRate;
    }

    public int getInterviewQuestionsCompleted() {
        return interviewQuestionsCompleted;
    }

    public void setInterviewQuestionsCompleted(int interviewQuestionsCompleted) {
        this.interviewQuestionsCompleted = interviewQuestionsCompleted;
    }

    public int getTotalInterviewQuestions() {
        return totalInterviewQuestions;
    }

    public void setTotalInterviewQuestions(int totalInterviewQuestions) {
        this.totalInterviewQuestions = totalInterviewQuestions;
    }

    public Map<String, Long> getApplicationsByStage() {
        return applicationsByStage;
    }

    public void setApplicationsByStage(Map<String, Long> applicationsByStage) {
        this.applicationsByStage = applicationsByStage;
    }
}
