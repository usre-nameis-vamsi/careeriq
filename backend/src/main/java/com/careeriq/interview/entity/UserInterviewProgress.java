package com.careeriq.interview.entity;

import com.careeriq.user.User;
import jakarta.persistence.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity
@Table(name = "user_interview_progress", uniqueConstraints = {
    @UniqueConstraint(name = "uk_user_interview_progress", columnNames = {"user_id", "question_id"})
})
public class UserInterviewProgress {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "question_id", nullable = false)
    private InterviewQuestion question;

    @Column(name = "completed", nullable = false)
    private boolean completed = false;

    @UpdateTimestamp
    @Column(name = "last_reviewed_at", nullable = false)
    private Instant lastReviewedAt;

    public UserInterviewProgress() {
    }

    public UserInterviewProgress(User user, InterviewQuestion question, boolean completed) {
        this.user = user;
        this.question = question;
        this.completed = completed;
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

    public InterviewQuestion getQuestion() {
        return question;
    }

    public void setQuestion(InterviewQuestion question) {
        this.question = question;
    }

    public boolean isCompleted() {
        return completed;
    }

    public void setCompleted(boolean completed) {
        this.completed = completed;
    }

    public Instant getLastReviewedAt() {
        return lastReviewedAt;
    }

    public void setLastReviewedAt(Instant lastReviewedAt) {
        this.lastReviewedAt = lastReviewedAt;
    }
}
