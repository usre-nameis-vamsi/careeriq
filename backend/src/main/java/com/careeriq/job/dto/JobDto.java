package com.careeriq.job.dto;

import com.careeriq.job.entity.Job;
import java.time.Instant;

public class JobDto {
    private Long id;
    private String title;
    private String company;
    private String description;
    private String requiredSkills;
    private String preferredSkills;
    private String location;
    private String employmentType;
    private String experienceLevel;
    private String salaryRange;
    private String applicationUrl;
    private String status;
    private Integer matchScore;
    private boolean isSaved;
    private Instant postedDate;
    private Instant createdAt;
    private String providerName;
    private String externalJobId;
    private Instant lastVerifiedAt;
    private String jobStatus;
    private String workArrangement;
    private String canonicalUrl;
    private String employerLogoUrl;

    public JobDto() {
    }

    public static JobDto fromEntity(Job job, boolean isSaved) {
        JobDto dto = new JobDto();
        dto.setId(job.getId());
        dto.setTitle(job.getTitle());
        dto.setCompany(job.getCompany());
        dto.setDescription(job.getDescription());
        dto.setRequiredSkills(job.getRequiredSkills());
        dto.setPreferredSkills(job.getPreferredSkills());
        dto.setLocation(job.getLocation());
        dto.setEmploymentType(job.getEmploymentType());
        dto.setExperienceLevel(job.getExperienceLevel());
        dto.setSalaryRange(job.getSalaryRange());
        dto.setApplicationUrl(job.getApplicationUrl());
        dto.setStatus(job.getStatus());
        dto.setMatchScore(job.getMatchScore());
        dto.setSaved(isSaved);
        dto.setPostedDate(job.getPostedDate());
        dto.setCreatedAt(job.getCreatedAt());
        dto.setProviderName(job.getProviderName());
        dto.setExternalJobId(job.getExternalJobId());
        dto.setLastVerifiedAt(job.getLastVerifiedAt());
        dto.setJobStatus(job.getJobStatus() != null ? job.getJobStatus() : job.getStatus());
        dto.setWorkArrangement(job.getWorkArrangement());
        dto.setCanonicalUrl(job.getCanonicalUrl());
        dto.setEmployerLogoUrl(job.getEmployerLogoUrl());
        return dto;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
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

    public boolean isSaved() {
        return isSaved;
    }

    public void setSaved(boolean saved) {
        isSaved = saved;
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

    public Instant getLastVerifiedAt() {
        return lastVerifiedAt;
    }

    public void setLastVerifiedAt(Instant lastVerifiedAt) {
        this.lastVerifiedAt = lastVerifiedAt;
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

    public String getCanonicalUrl() {
        return canonicalUrl;
    }

    public void setCanonicalUrl(String canonicalUrl) {
        this.canonicalUrl = canonicalUrl;
    }

    public String getEmployerLogoUrl() {
        return employerLogoUrl;
    }

    public void setEmployerLogoUrl(String employerLogoUrl) {
        this.employerLogoUrl = employerLogoUrl;
    }
}
