package com.careeriq.job.entity;

import com.careeriq.user.User;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity
@Table(name = "jobs")
public class Job {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @NotBlank(message = "Job title is required")
    @Column(name = "title", nullable = false)
    private String title;

    @NotBlank(message = "Company name is required")
    @Column(name = "company", nullable = false)
    private String company;

    @NotBlank(message = "Job description is required")
    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "required_skills", columnDefinition = "TEXT")
    private String requiredSkills;

    @Column(name = "preferred_skills", columnDefinition = "TEXT")
    private String preferredSkills;

    @Column(name = "location")
    private String location;

    @Column(name = "employment_type")
    private String employmentType = "Full-time";

    @Column(name = "experience_level")
    private String experienceLevel = "Mid-Senior";

    @Column(name = "salary_range")
    private String salaryRange;

    @Column(name = "application_url")
    private String applicationUrl;

    @Column(name = "status", nullable = false)
    private String status = "ACTIVE";

    @Column(name = "match_score")
    private Integer matchScore = 85;

    @Column(name = "provider_name")
    private String providerName = "MANUAL";

    @Column(name = "external_job_id")
    private String externalJobId;

    @Column(name = "canonical_url")
    private String canonicalUrl;

    @Column(name = "last_verified_at")
    private Instant lastVerifiedAt = Instant.now();

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "job_status")
    private String jobStatus = "ACTIVE";

    @Column(name = "work_arrangement")
    private String workArrangement = "REMOTE";

    @Column(name = "salary_min")
    private java.math.BigDecimal salaryMin;

    @Column(name = "salary_max")
    private java.math.BigDecimal salaryMax;

    @Column(name = "salary_currency")
    private String salaryCurrency = "USD";

    @Column(name = "normalized_description", columnDefinition = "TEXT")
    private String normalizedDescription;

    @Column(name = "employer_logo_url")
    private String employerLogoUrl;

    @CreationTimestamp
    @Column(name = "posted_date", nullable = false)
    private Instant postedDate;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Job() {
    }

    public Job(String title, String company, String description, String requiredSkills,
               String preferredSkills, String location, String employmentType,
               String experienceLevel, String salaryRange, String applicationUrl) {
        this.title = title;
        this.company = company;
        this.description = description;
        this.requiredSkills = requiredSkills;
        this.preferredSkills = preferredSkills;
        this.location = location;
        this.employmentType = employmentType != null ? employmentType : "Full-time";
        this.experienceLevel = experienceLevel != null ? experienceLevel : "Mid-Senior";
        this.salaryRange = salaryRange;
        this.applicationUrl = applicationUrl;
        this.status = "ACTIVE";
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

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getCompany() {
        return company;
    }

    public void setCompany(String company) {
        this.company = company;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getRequiredSkills() {
        return requiredSkills;
    }

    public void setRequiredSkills(String requiredSkills) {
        this.requiredSkills = requiredSkills;
    }

    public String getPreferredSkills() {
        return preferredSkills;
    }

    public void setPreferredSkills(String preferredSkills) {
        this.preferredSkills = preferredSkills;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public String getEmploymentType() {
        return employmentType;
    }

    public void setEmploymentType(String employmentType) {
        this.employmentType = employmentType;
    }

    public String getExperienceLevel() {
        return experienceLevel;
    }

    public void setExperienceLevel(String experienceLevel) {
        this.experienceLevel = experienceLevel;
    }

    public String getSalaryRange() {
        return salaryRange;
    }

    public void setSalaryRange(String salaryRange) {
        this.salaryRange = salaryRange;
    }

    public String getApplicationUrl() {
        return applicationUrl;
    }

    public void setApplicationUrl(String applicationUrl) {
        this.applicationUrl = applicationUrl;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Integer getMatchScore() {
        return matchScore;
    }

    public void setMatchScore(Integer matchScore) {
        this.matchScore = matchScore;
    }

    public Instant getPostedDate() {
        return postedDate;
    }

    public void setPostedDate(Instant postedDate) {
        this.postedDate = postedDate;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public String getProviderName() {
        return providerName;
    }

    public void setProviderName(String providerName) {
        this.providerName = providerName;
    }

    public String getExternalJobId() {
        return externalJobId;
    }

    public void setExternalJobId(String externalJobId) {
        this.externalJobId = externalJobId;
    }

    public String getCanonicalUrl() {
        return canonicalUrl;
    }

    public void setCanonicalUrl(String canonicalUrl) {
        this.canonicalUrl = canonicalUrl;
    }

    public Instant getLastVerifiedAt() {
        return lastVerifiedAt;
    }

    public void setLastVerifiedAt(Instant lastVerifiedAt) {
        this.lastVerifiedAt = lastVerifiedAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public String getJobStatus() {
        return jobStatus;
    }

    public void setJobStatus(String jobStatus) {
        this.jobStatus = jobStatus;
    }

    public String getWorkArrangement() {
        return workArrangement;
    }

    public void setWorkArrangement(String workArrangement) {
        this.workArrangement = workArrangement;
    }

    public java.math.BigDecimal getSalaryMin() {
        return salaryMin;
    }

    public void setSalaryMin(java.math.BigDecimal salaryMin) {
        this.salaryMin = salaryMin;
    }

    public java.math.BigDecimal getSalaryMax() {
        return salaryMax;
    }

    public void setSalaryMax(java.math.BigDecimal salaryMax) {
        this.salaryMax = salaryMax;
    }

    public String getSalaryCurrency() {
        return salaryCurrency;
    }

    public void setSalaryCurrency(String salaryCurrency) {
        this.salaryCurrency = salaryCurrency;
    }

    public String getNormalizedDescription() {
        return normalizedDescription;
    }

    public void setNormalizedDescription(String normalizedDescription) {
        this.normalizedDescription = normalizedDescription;
    }

    public String getEmployerLogoUrl() {
        return employerLogoUrl;
    }

    public void setEmployerLogoUrl(String employerLogoUrl) {
        this.employerLogoUrl = employerLogoUrl;
    }
}
