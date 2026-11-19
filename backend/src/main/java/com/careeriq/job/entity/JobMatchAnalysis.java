package com.careeriq.job.entity;

import com.careeriq.resume.entity.Resume;
import com.careeriq.user.User;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(name = "job_match_analyses")
public class JobMatchAnalysis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resume_id", nullable = false)
    private Resume resume;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id")
    private Job job;

    @Column(name = "job_title", nullable = false)
    private String jobTitle;

    @Column(name = "company_name")
    private String companyName;

    @Column(name = "overall_match_score", nullable = false)
    private Integer overallMatchScore = 0;

    @Column(name = "skills_match_score", nullable = false)
    private Integer skillsMatchScore = 0;

    @Column(name = "experience_relevance_score", nullable = false)
    private Integer experienceRelevanceScore = 0;

    @Column(name = "keyword_alignment_score", nullable = false)
    private Integer keywordAlignmentScore = 0;

    @Column(name = "education_alignment_score", nullable = false)
    private Integer educationAlignmentScore = 0;

    @Column(name = "mandatory_coverage_score", nullable = false)
    private Integer mandatoryCoverageScore = 0;

    @Column(name = "preferred_coverage_score", nullable = false)
    private Integer preferredCoverageScore = 0;

    @Column(name = "score_explanation", columnDefinition = "TEXT")
    private String scoreExplanation;

    @Column(name = "requirements_breakdown_json", columnDefinition = "TEXT")
    private String requirementsBreakdownJson;

    @Column(name = "missing_skills_json", columnDefinition = "TEXT")
    private String missingSkillsJson;

    @Column(name = "matching_skills_json", columnDefinition = "TEXT")
    private String matchingSkillsJson;

    @Column(name = "learning_recommendations_json", columnDefinition = "TEXT")
    private String learningRecommendationsJson;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public JobMatchAnalysis() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public Resume getResume() {
        return resume;
    }

    public void setResume(Resume resume) {
        this.resume = resume;
    }

    public Job getJob() {
        return job;
    }

    public void setJob(Job job) {
        this.job = job;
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

    public Integer getOverallMatchScore() {
        return overallMatchScore;
    }

    public void setOverallMatchScore(Integer overallMatchScore) {
        this.overallMatchScore = overallMatchScore;
    }

    public Integer getSkillsMatchScore() {
        return skillsMatchScore;
    }

    public void setSkillsMatchScore(Integer skillsMatchScore) {
        this.skillsMatchScore = skillsMatchScore;
    }

    public Integer getExperienceRelevanceScore() {
        return experienceRelevanceScore;
    }

    public void setExperienceRelevanceScore(Integer experienceRelevanceScore) {
        this.experienceRelevanceScore = experienceRelevanceScore;
    }

    public Integer getKeywordAlignmentScore() {
        return keywordAlignmentScore;
    }

    public void setKeywordAlignmentScore(Integer keywordAlignmentScore) {
        this.keywordAlignmentScore = keywordAlignmentScore;
    }

    public Integer getEducationAlignmentScore() {
        return educationAlignmentScore;
    }

    public void setEducationAlignmentScore(Integer educationAlignmentScore) {
        this.educationAlignmentScore = educationAlignmentScore;
    }

    public Integer getMandatoryCoverageScore() {
        return mandatoryCoverageScore;
    }

    public void setMandatoryCoverageScore(Integer mandatoryCoverageScore) {
        this.mandatoryCoverageScore = mandatoryCoverageScore;
    }

    public Integer getPreferredCoverageScore() {
        return preferredCoverageScore;
    }

    public void setPreferredCoverageScore(Integer preferredCoverageScore) {
        this.preferredCoverageScore = preferredCoverageScore;
    }

    public String getScoreExplanation() {
        return scoreExplanation;
    }

    public void setScoreExplanation(String scoreExplanation) {
        this.scoreExplanation = scoreExplanation;
    }

    public String getRequirementsBreakdownJson() {
        return requirementsBreakdownJson;
    }

    public void setRequirementsBreakdownJson(String requirementsBreakdownJson) {
        this.requirementsBreakdownJson = requirementsBreakdownJson;
    }

    public String getMissingSkillsJson() {
        return missingSkillsJson;
    }

    public void setMissingSkillsJson(String missingSkillsJson) {
        this.missingSkillsJson = missingSkillsJson;
    }

    public String getMatchingSkillsJson() {
        return matchingSkillsJson;
    }

    public void setMatchingSkillsJson(String matchingSkillsJson) {
        this.matchingSkillsJson = matchingSkillsJson;
    }

    public String getLearningRecommendationsJson() {
        return learningRecommendationsJson;
    }

    public void setLearningRecommendationsJson(String learningRecommendationsJson) {
        this.learningRecommendationsJson = learningRecommendationsJson;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
