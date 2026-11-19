package com.careeriq.interview.entity;

import com.careeriq.user.User;
import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "quiz_attempts")
public class QuizAttempt {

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
    private String difficulty;

    @Column(name = "attempt_number", nullable = false)
    private Integer attemptNumber = 1;

    @Column(name = "total_questions", nullable = false)
    private Integer totalQuestions;

    @Column(name = "correct_answers", nullable = false)
    private Integer correctAnswers = 0;

    @Column(name = "score_percentage", nullable = false)
    private Integer scorePercentage = 0;

    @Column(name = "passed", nullable = false)
    private Boolean passed = false;

    @Column(name = "time_spent_seconds", nullable = false)
    private Integer timeSpentSeconds = 0;

    @Column(name = "status", nullable = false, length = 32)
    private String status = "IN_PROGRESS"; // IN_PROGRESS, COMPLETED, TIMED_OUT

    @Column(name = "started_at", nullable = false)
    private OffsetDateTime startedAt;

    @Column(name = "submitted_at")
    private OffsetDateTime submittedAt;

    @OneToMany(mappedBy = "attempt", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<QuizAttemptAnswer> answers = new ArrayList<>();

    public QuizAttempt() {
    }

    public QuizAttempt(User user, String category, String subsectionId, String subsectionTitle, String difficulty, int attemptNumber, int totalQuestions) {
        this.user = user;
        this.category = category;
        this.subsectionId = subsectionId;
        this.subsectionTitle = subsectionTitle;
        this.difficulty = difficulty != null ? difficulty : "Mid";
        this.attemptNumber = attemptNumber;
        this.totalQuestions = totalQuestions;
        this.correctAnswers = 0;
        this.scorePercentage = 0;
        this.passed = false;
        this.timeSpentSeconds = 0;
        this.status = "IN_PROGRESS";
        this.startedAt = OffsetDateTime.now();
    }

    public void addAnswer(QuizAttemptAnswer answer) {
        answers.add(answer);
        answer.setAttempt(this);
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
        return difficulty;
    }

    public void setDifficulty(String difficulty) {
        this.difficulty = difficulty;
    }

    public Integer getAttemptNumber() {
        return attemptNumber != null ? attemptNumber : 1;
    }

    public void setAttemptNumber(Integer attemptNumber) {
        this.attemptNumber = attemptNumber;
    }

    public Integer getTotalQuestions() {
        return totalQuestions != null ? totalQuestions : 0;
    }

    public void setTotalQuestions(Integer totalQuestions) {
        this.totalQuestions = totalQuestions;
    }

    public Integer getCorrectAnswers() {
        return correctAnswers != null ? correctAnswers : 0;
    }

    public void setCorrectAnswers(Integer correctAnswers) {
        this.correctAnswers = correctAnswers;
    }

    public Integer getScorePercentage() {
        return scorePercentage != null ? scorePercentage : 0;
    }

    public void setScorePercentage(Integer scorePercentage) {
        this.scorePercentage = scorePercentage;
    }

    public Boolean getPassed() {
        return passed != null && passed;
    }

    public void setPassed(Boolean passed) {
        this.passed = passed;
    }

    public Integer getTimeSpentSeconds() {
        return timeSpentSeconds != null ? timeSpentSeconds : 0;
    }

    public void setTimeSpentSeconds(Integer timeSpentSeconds) {
        this.timeSpentSeconds = timeSpentSeconds;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public OffsetDateTime getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(OffsetDateTime startedAt) {
        this.startedAt = startedAt;
    }

    public OffsetDateTime getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(OffsetDateTime submittedAt) {
        this.submittedAt = submittedAt;
    }

    public List<QuizAttemptAnswer> getAnswers() {
        return answers;
    }

    public void setAnswers(List<QuizAttemptAnswer> answers) {
        this.answers = answers;
    }
}
