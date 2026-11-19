package com.careeriq.job.entity;

import com.careeriq.user.User;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(name = "job_search_history")
public class JobSearchHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "query")
    private String query;

    @Column(name = "location")
    private String location;

    @Column(name = "work_arrangement")
    private String workArrangement;

    @Column(name = "experience_level")
    private String experienceLevel;

    @Column(name = "provider_used")
    private String providerUsed;

    @Column(name = "results_count")
    private Integer resultsCount = 0;

    @CreationTimestamp
    @Column(name = "searched_at", nullable = false, updatable = false)
    private Instant searchedAt;

    public JobSearchHistory() {
        this.searchedAt = Instant.now();
    }

    public JobSearchHistory(User user, String query, String location, String workArrangement,
                            String experienceLevel, String providerUsed, Integer resultsCount) {
        this.user = user;
        this.query = query;
        this.location = location;
        this.workArrangement = workArrangement;
        this.experienceLevel = experienceLevel;
        this.providerUsed = providerUsed;
        this.resultsCount = resultsCount != null ? resultsCount : 0;
        this.searchedAt = Instant.now();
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

    public String getQuery() {
        return query;
    }

    public void setQuery(String query) {
        this.query = query;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public String getWorkArrangement() {
        return workArrangement;
    }

    public void setWorkArrangement(String workArrangement) {
        this.workArrangement = workArrangement;
    }

    public String getExperienceLevel() {
        return experienceLevel;
    }

    public void setExperienceLevel(String experienceLevel) {
        this.experienceLevel = experienceLevel;
    }

    public String getProviderUsed() {
        return providerUsed;
    }

    public void setProviderUsed(String providerUsed) {
        this.providerUsed = providerUsed;
    }

    public Integer getResultsCount() {
        return resultsCount;
    }

    public void setResultsCount(Integer resultsCount) {
        this.resultsCount = resultsCount;
    }

    public Instant getSearchedAt() {
        return searchedAt;
    }

    public void setSearchedAt(Instant searchedAt) {
        this.searchedAt = searchedAt;
    }
}
