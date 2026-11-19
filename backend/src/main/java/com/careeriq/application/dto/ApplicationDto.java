package com.careeriq.application.dto;

import com.careeriq.application.entity.Application;
import com.careeriq.application.entity.ApplicationHistory;
import com.careeriq.application.entity.ApplicationStage;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

public class ApplicationDto {

    private Long id;
    private Long jobId;
    private Long resumeId;
    private String companyName;
    private String company;
    private String jobTitle;
    private String roleTitle;
    private String jobLocation;
    private String jobUrl;
    private ApplicationStage currentStage;
    private ApplicationStage stage;
    private Instant applicationDate;
    private String expectedSalary;
    private String salary;
    private String recruiterContact;
    private String recruiterName;
    private String recruiterEmail;
    private String notes;
    private LocalDate nextFollowUpDate;
    private LocalDate followUpDate;
    private List<ApplicationHistoryDto> history;
    private Instant createdAt;
    private Instant updatedAt;

    public ApplicationDto() {
    }

    public static ApplicationDto fromEntity(Application app) {
        ApplicationDto dto = new ApplicationDto();
        dto.setId(app.getId());
        dto.setJobId(app.getJob() != null ? app.getJob().getId() : null);
        dto.setResumeId(app.getResume() != null ? app.getResume().getId() : null);

        // Fallbacks for Company & Role for legacy records
        String company = app.getCompanyName();
        if ((company == null || company.isBlank()) && app.getJob() != null) {
            company = app.getJob().getCompany();
        }
        if (company == null || company.isBlank()) {
            company = "Company not recorded";
        }
        dto.setCompanyName(company);
        dto.setCompany(company);

        String title = app.getJobTitle();
        if ((title == null || title.isBlank()) && app.getJob() != null) {
            title = app.getJob().getTitle();
        }
        if (title == null || title.isBlank()) {
            title = "Role not recorded";
        }
        dto.setJobTitle(title);
        dto.setRoleTitle(title);

        if (app.getJob() != null && app.getJob().getLocation() != null) {
            dto.setJobLocation(app.getJob().getLocation());
        }

        dto.setJobUrl(app.getJobUrl());
        dto.setCurrentStage(app.getCurrentStage());
        dto.setStage(app.getCurrentStage());
        dto.setApplicationDate(app.getApplicationDate());

        String sal = app.getExpectedSalary();
        if ((sal == null || sal.isBlank()) && app.getJob() != null) {
            sal = app.getJob().getSalaryRange();
        }
        dto.setExpectedSalary(sal);
        dto.setSalary(sal);

        String contact = app.getRecruiterContact();
        dto.setRecruiterContact(contact);
        if (contact != null && !contact.isBlank()) {
            if (contact.contains("@")) {
                dto.setRecruiterEmail(contact);
            } else {
                dto.setRecruiterName(contact);
            }
        }

        dto.setNotes(app.getNotes());
        dto.setNextFollowUpDate(app.getNextFollowUpDate());
        dto.setFollowUpDate(app.getNextFollowUpDate());
        dto.setCreatedAt(app.getCreatedAt());
        dto.setUpdatedAt(app.getUpdatedAt());

        if (app.getHistory() != null) {
            dto.setHistory(app.getHistory().stream()
                .map(ApplicationHistoryDto::fromEntity)
                .collect(Collectors.toList()));
        } else {
            dto.setHistory(Collections.emptyList());
        }

        return dto;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getJobId() {
        return jobId;
    }

    public void setJobId(Long jobId) {
        this.jobId = jobId;
    }

    public Long getResumeId() {
        return resumeId;
    }

    public void setResumeId(Long resumeId) {
        this.resumeId = resumeId;
    }

    public String getCompanyName() {
        return companyName;
    }

    public void setCompanyName(String companyName) {
        this.companyName = companyName;
        this.company = companyName;
    }

    public String getCompany() {
        return company != null ? company : companyName;
    }

    public void setCompany(String company) {
        this.company = company;
        if (this.companyName == null || this.companyName.isBlank()) {
            this.companyName = company;
        }
    }

    public String getJobTitle() {
        return jobTitle;
    }

    public void setJobTitle(String jobTitle) {
        this.jobTitle = jobTitle;
        this.roleTitle = jobTitle;
    }

    public String getRoleTitle() {
        return roleTitle != null ? roleTitle : jobTitle;
    }

    public void setRoleTitle(String roleTitle) {
        this.roleTitle = roleTitle;
        if (this.jobTitle == null || this.jobTitle.isBlank()) {
            this.jobTitle = roleTitle;
        }
    }

    public String getJobLocation() {
        return jobLocation;
    }

    public void setJobLocation(String jobLocation) {
        this.jobLocation = jobLocation;
    }

    public String getJobUrl() {
        return jobUrl;
    }

    public void setJobUrl(String jobUrl) {
        this.jobUrl = jobUrl;
    }

    public ApplicationStage getCurrentStage() {
        return currentStage;
    }

    public void setCurrentStage(ApplicationStage currentStage) {
        this.currentStage = currentStage;
        this.stage = currentStage;
    }

    public ApplicationStage getStage() {
        return stage != null ? stage : currentStage;
    }

    public void setStage(ApplicationStage stage) {
        this.stage = stage;
        if (this.currentStage == null) {
            this.currentStage = stage;
        }
    }

    public Instant getApplicationDate() {
        return applicationDate;
    }

    public void setApplicationDate(Instant applicationDate) {
        this.applicationDate = applicationDate;
    }

    public String getExpectedSalary() {
        return expectedSalary;
    }

    public void setExpectedSalary(String expectedSalary) {
        this.expectedSalary = expectedSalary;
        this.salary = expectedSalary;
    }

    public String getSalary() {
        return salary != null ? salary : expectedSalary;
    }

    public void setSalary(String salary) {
        this.salary = salary;
        if (this.expectedSalary == null || this.expectedSalary.isBlank()) {
            this.expectedSalary = salary;
        }
    }

    public String getRecruiterContact() {
        return recruiterContact;
    }

    public void setRecruiterContact(String recruiterContact) {
        this.recruiterContact = recruiterContact;
    }

    public String getRecruiterName() {
        return recruiterName;
    }

    public void setRecruiterName(String recruiterName) {
        this.recruiterName = recruiterName;
    }

    public String getRecruiterEmail() {
        return recruiterEmail;
    }

    public void setRecruiterEmail(String recruiterEmail) {
        this.recruiterEmail = recruiterEmail;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public LocalDate getNextFollowUpDate() {
        return nextFollowUpDate;
    }

    public void setNextFollowUpDate(LocalDate nextFollowUpDate) {
        this.nextFollowUpDate = nextFollowUpDate;
        this.followUpDate = nextFollowUpDate;
    }

    public LocalDate getFollowUpDate() {
        return followUpDate != null ? followUpDate : nextFollowUpDate;
    }

    public void setFollowUpDate(LocalDate followUpDate) {
        this.followUpDate = followUpDate;
        if (this.nextFollowUpDate == null) {
            this.nextFollowUpDate = followUpDate;
        }
    }

    public List<ApplicationHistoryDto> getHistory() {
        return history;
    }

    public void setHistory(List<ApplicationHistoryDto> history) {
        this.history = history;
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
}
