package com.careeriq.application.dto;

import com.careeriq.application.entity.ApplicationStage;
import jakarta.validation.constraints.AssertTrue;
import java.time.LocalDate;

public class ApplicationCreateRequest {

    private Long jobId;
    private Long resumeId;

    private String companyName;
    private String company;

    private String jobTitle;
    private String roleTitle;

    private String jobLocation;
    private String jobUrl;
    private ApplicationStage stage = ApplicationStage.APPLIED;
    private String expectedSalary;
    private String salary;
    private String recruiterContact;
    private String recruiterName;
    private String recruiterEmail;
    private String notes;
    private String nextStep;
    private LocalDate nextFollowUpDate;
    private LocalDate followUpDate;

    public ApplicationCreateRequest() {
    }

    @AssertTrue(message = "Company name is required")
    public boolean isCompanyProvided() {
        return (companyName != null && !companyName.isBlank()) || (company != null && !company.isBlank());
    }

    @AssertTrue(message = "Job title is required")
    public boolean isJobTitleProvided() {
        return (jobTitle != null && !jobTitle.isBlank()) || (roleTitle != null && !roleTitle.isBlank());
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
        return (companyName != null && !companyName.isBlank()) ? companyName : company;
    }

    public void setCompanyName(String companyName) {
        this.companyName = companyName;
        if (this.company == null) this.company = companyName;
    }

    public String getCompany() {
        return (company != null && !company.isBlank()) ? company : companyName;
    }

    public void setCompany(String company) {
        this.company = company;
        if (this.companyName == null || this.companyName.isBlank()) {
            this.companyName = company;
        }
    }

    public String getJobTitle() {
        return (jobTitle != null && !jobTitle.isBlank()) ? jobTitle : roleTitle;
    }

    public void setJobTitle(String jobTitle) {
        this.jobTitle = jobTitle;
        if (this.roleTitle == null) this.roleTitle = jobTitle;
    }

    public String getRoleTitle() {
        return (roleTitle != null && !roleTitle.isBlank()) ? roleTitle : jobTitle;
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

    public ApplicationStage getStage() {
        return stage != null ? stage : ApplicationStage.APPLIED;
    }

    public void setStage(ApplicationStage stage) {
        this.stage = stage;
    }

    public String getExpectedSalary() {
        return (expectedSalary != null && !expectedSalary.isBlank()) ? expectedSalary : salary;
    }

    public void setExpectedSalary(String expectedSalary) {
        this.expectedSalary = expectedSalary;
        if (this.salary == null) this.salary = expectedSalary;
    }

    public String getSalary() {
        return (salary != null && !salary.isBlank()) ? salary : expectedSalary;
    }

    public void setSalary(String salary) {
        this.salary = salary;
        if (this.expectedSalary == null || this.expectedSalary.isBlank()) {
            this.expectedSalary = salary;
        }
    }

    public String getRecruiterContact() {
        if (recruiterContact != null && !recruiterContact.isBlank()) {
            return recruiterContact;
        }
        if (recruiterEmail != null && !recruiterEmail.isBlank()) {
            return (recruiterName != null && !recruiterName.isBlank()) ? recruiterName + " <" + recruiterEmail + ">" : recruiterEmail;
        }
        return recruiterName;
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

    public String getNextStep() {
        return nextStep;
    }

    public void setNextStep(String nextStep) {
        this.nextStep = nextStep;
    }

    public LocalDate getNextFollowUpDate() {
        return nextFollowUpDate != null ? nextFollowUpDate : followUpDate;
    }

    public void setNextFollowUpDate(LocalDate nextFollowUpDate) {
        this.nextFollowUpDate = nextFollowUpDate;
        if (this.followUpDate == null) this.followUpDate = nextFollowUpDate;
    }

    public LocalDate getFollowUpDate() {
        return followUpDate != null ? followUpDate : nextFollowUpDate;
    }

    public void setFollowUpDate(LocalDate followUpDate) {
        this.followUpDate = followUpDate;
        if (this.nextFollowUpDate == null) this.nextFollowUpDate = followUpDate;
    }
}
