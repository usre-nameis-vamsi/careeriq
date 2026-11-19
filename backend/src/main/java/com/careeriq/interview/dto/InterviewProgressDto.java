package com.careeriq.interview.dto;

import java.util.Map;

public class InterviewProgressDto {

    private long totalQuestions;
    private long completedQuestions;
    private long bookmarkedQuestions;
    private int overallPercentage;
    private Map<String, Integer> categoryPercentages;

    public InterviewProgressDto() {
    }

    public InterviewProgressDto(long totalQuestions, long completedQuestions, long bookmarkedQuestions,
                                int overallPercentage, Map<String, Integer> categoryPercentages) {
        this.totalQuestions = totalQuestions;
        this.completedQuestions = completedQuestions;
        this.bookmarkedQuestions = bookmarkedQuestions;
        this.overallPercentage = overallPercentage;
        this.categoryPercentages = categoryPercentages;
    }

    public long getTotalQuestions() {
        return totalQuestions;
    }

    public void setTotalQuestions(long totalQuestions) {
        this.totalQuestions = totalQuestions;
    }

    public long getCompletedQuestions() {
        return completedQuestions;
    }

    public void setCompletedQuestions(long completedQuestions) {
        this.completedQuestions = completedQuestions;
    }

    public long getBookmarkedQuestions() {
        return bookmarkedQuestions;
    }

    public void setBookmarkedQuestions(long bookmarkedQuestions) {
        this.bookmarkedQuestions = bookmarkedQuestions;
    }

    public int getOverallPercentage() {
        return overallPercentage;
    }

    public void setOverallPercentage(int overallPercentage) {
        this.overallPercentage = overallPercentage;
    }

    public Map<String, Integer> getCategoryPercentages() {
        return categoryPercentages;
    }

    public void setCategoryPercentages(Map<String, Integer> categoryPercentages) {
        this.categoryPercentages = categoryPercentages;
    }
}
