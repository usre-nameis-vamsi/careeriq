package com.careeriq.interview.entity;

import com.careeriq.user.User;
import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "user_subsection_progress", uniqueConstraints = {
        @UniqueConstraint(name = "uk_user_cat_subsection", columnNames = {"user_id", "category", "subsection_id"})
})
public class UserSubsectionProgress {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "category", nullable = false, length = 64)
    private String category;

    @Column(name = "subsection_id", nullable = false, length = 128)
    private String subsectionId;

    @Column(name = "subsection_title", nullable = false)
    private String subsectionTitle;

    @Column(name = "difficulty", nullable = false, length = 32)
    private String difficulty = "Mid";

    @Column(name = "learning_completed", nullable = false)
    private Boolean learningCompleted = false;

    @Column(name = "learning_completed_at")
    private OffsetDateTime learningCompletedAt;

    @Column(name = "quiz_completed", nullable = false)
    private Boolean quizCompleted = false;

    @Column(name = "quiz_completed_at")
    private OffsetDateTime quizCompletedAt;

    @Column(name = "best_quiz_score")
    private Integer bestQuizScore = 0;

    @Column(name = "attempts_count")
    private Integer attemptsCount = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    public UserSubsectionProgress() {
    }

    public UserSubsectionProgress(User user, String category, String subsectionId, String subsectionTitle) {
        this(user, category, subsectionId, subsectionTitle, "Mid");
    }

    public UserSubsectionProgress(User user, String category, String subsectionId, String subsectionTitle, String difficulty) {
        this.user = user;
        this.category = category;
        this.subsectionId = subsectionId;
        this.subsectionTitle = subsectionTitle;
        this.difficulty = (difficulty != null && !difficulty.isBlank()) ? difficulty : "Mid";
        this.learningCompleted = false;
        this.quizCompleted = false;
        this.bestQuizScore = 0;
        this.attemptsCount = 0;
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = OffsetDateTime.now();
        this.updatedAt = OffsetDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = OffsetDateTime.now();
    }

    public boolean isFullyCompleted() {
        return Boolean.TRUE.equals(learningCompleted) && Boolean.TRUE.equals(quizCompleted);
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

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getSubsectionId() {
        return subsectionId;
    }

    public void setSubsectionId(String subsectionId) {
        this.subsectionId = subsectionId;
    }

    public String getSubsectionTitle() {
        return subsectionTitle;
    }

    public void setSubsectionTitle(String subsectionTitle) {
        this.subsectionTitle = subsectionTitle;
    }

    public String getDifficulty() {
        return difficulty != null ? difficulty : "Mid";
    }

    public void setDifficulty(String difficulty) {
        this.difficulty = (difficulty != null && !difficulty.isBlank()) ? difficulty : "Mid";
    }

    public Boolean getLearningCompleted() {
        return learningCompleted != null && learningCompleted;
    }

    public void setLearningCompleted(Boolean learningCompleted) {
        this.learningCompleted = learningCompleted;
        if (Boolean.TRUE.equals(learningCompleted) && this.learningCompletedAt == null) {
            this.learningCompletedAt = OffsetDateTime.now();
        }
    }

    public OffsetDateTime getLearningCompletedAt() {
        return learningCompletedAt;
    }

    public void setLearningCompletedAt(OffsetDateTime learningCompletedAt) {
        this.learningCompletedAt = learningCompletedAt;
    }

    public Boolean getQuizCompleted() {
        return quizCompleted != null && quizCompleted;
    }

    public void setQuizCompleted(Boolean quizCompleted) {
        this.quizCompleted = quizCompleted;
        if (Boolean.TRUE.equals(quizCompleted) && this.quizCompletedAt == null) {
            this.quizCompletedAt = OffsetDateTime.now();
        }
    }

    public OffsetDateTime getQuizCompletedAt() {
        return quizCompletedAt;
    }

    public void setQuizCompletedAt(OffsetDateTime quizCompletedAt) {
        this.quizCompletedAt = quizCompletedAt;
    }

    public Integer getBestQuizScore() {
        return bestQuizScore != null ? bestQuizScore : 0;
    }

    public void setBestQuizScore(Integer bestQuizScore) {
        this.bestQuizScore = bestQuizScore;
    }

    public Integer getAttemptsCount() {
        return attemptsCount != null ? attemptsCount : 0;
    }

    public void setAttemptsCount(Integer attemptsCount) {
        this.attemptsCount = attemptsCount;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
