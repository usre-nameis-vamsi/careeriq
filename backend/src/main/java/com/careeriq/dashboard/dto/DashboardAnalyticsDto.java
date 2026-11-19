package com.careeriq.dashboard.dto;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class DashboardAnalyticsDto {

    private Map<String, Long> stageDistribution;
    private Map<String, Long> stageCounts;
    private List<AtsScoreTrendItem> atsScoreHistory;
    private List<Integer> recentMatchScores;
    private List<ApplicationMonthTrendItem> monthlyApplications;
    private Map<String, Integer> categoryCompletion;
    private Map<String, Integer> categoryProgress;

    public DashboardAnalyticsDto() {
    }

    public DashboardAnalyticsDto(Map<String, Long> stageDistribution,
                                 List<AtsScoreTrendItem> atsScoreHistory,
                                 List<ApplicationMonthTrendItem> monthlyApplications,
                                 Map<String, Integer> categoryCompletion) {
        this.stageDistribution = stageDistribution;
        this.stageCounts = stageDistribution != null ? new LinkedHashMap<>(stageDistribution) : new LinkedHashMap<>();
        this.atsScoreHistory = atsScoreHistory;
        if (atsScoreHistory != null) {
            this.recentMatchScores = atsScoreHistory.stream().map(AtsScoreTrendItem::getScore).toList();
        } else {
            this.recentMatchScores = new ArrayList<>();
        }
        this.monthlyApplications = monthlyApplications;
        this.categoryCompletion = categoryCompletion;
        this.categoryProgress = categoryCompletion != null ? new LinkedHashMap<>(categoryCompletion) : new LinkedHashMap<>();
    }

    public static class AtsScoreTrendItem {
        private String label;
        private int score;

        public AtsScoreTrendItem() {}
        public AtsScoreTrendItem(String label, int score) {
            this.label = label;
            this.score = score;
        }
        public String getLabel() { return label; }
        public void setLabel(String label) { this.label = label; }
        public int getScore() { return score; }
        public void setScore(int score) { this.score = score; }
    }

    public static class ApplicationMonthTrendItem {
        private String month;
        private long count;

        public ApplicationMonthTrendItem() {}
        public ApplicationMonthTrendItem(String month, long count) {
            this.month = month;
            this.count = count;
        }
        public String getMonth() { return month; }
        public void setMonth(String month) { this.month = month; }
        public long getCount() { return count; }
        public void setCount(long count) { this.count = count; }
    }

    public Map<String, Long> getStageDistribution() {
        return stageDistribution;
    }

    public void setStageDistribution(Map<String, Long> stageDistribution) {
        this.stageDistribution = stageDistribution;
        if (this.stageCounts == null && stageDistribution != null) {
            this.stageCounts = new LinkedHashMap<>(stageDistribution);
        }
    }

    public Map<String, Long> getStageCounts() {
        return stageCounts != null ? stageCounts : stageDistribution;
    }

    public void setStageCounts(Map<String, Long> stageCounts) {
        this.stageCounts = stageCounts;
        if (this.stageDistribution == null) {
            this.stageDistribution = stageCounts;
        }
    }

    public List<AtsScoreTrendItem> getAtsScoreHistory() {
        return atsScoreHistory;
    }

    public void setAtsScoreHistory(List<AtsScoreTrendItem> atsScoreHistory) {
        this.atsScoreHistory = atsScoreHistory;
        if (atsScoreHistory != null) {
            this.recentMatchScores = atsScoreHistory.stream().map(AtsScoreTrendItem::getScore).toList();
        }
    }

    public List<Integer> getRecentMatchScores() {
        return recentMatchScores;
    }

    public void setRecentMatchScores(List<Integer> recentMatchScores) {
        this.recentMatchScores = recentMatchScores;
    }

    public List<ApplicationMonthTrendItem> getMonthlyApplications() {
        return monthlyApplications;
    }

    public void setMonthlyApplications(List<ApplicationMonthTrendItem> monthlyApplications) {
        this.monthlyApplications = monthlyApplications;
    }

    public Map<String, Integer> getCategoryCompletion() {
        return categoryCompletion;
    }

    public void setCategoryCompletion(Map<String, Integer> categoryCompletion) {
        this.categoryCompletion = categoryCompletion;
        if (this.categoryProgress == null && categoryCompletion != null) {
            this.categoryProgress = new LinkedHashMap<>(categoryCompletion);
        }
    }

    public Map<String, Integer> getCategoryProgress() {
        return categoryProgress != null ? categoryProgress : categoryCompletion;
    }

    public void setCategoryProgress(Map<String, Integer> categoryProgress) {
        this.categoryProgress = categoryProgress;
        if (this.categoryCompletion == null) {
            this.categoryCompletion = categoryProgress;
        }
    }
}
