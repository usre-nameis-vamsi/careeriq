package com.careeriq.resume.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResumeCreateRequest(
        @NotBlank(message = "Resume title is required")
        @Size(max = 255, message = "Title cannot exceed 255 characters")
        String title,

        @NotBlank(message = "Candidate full name is required")
        @Size(max = 255, message = "Candidate name cannot exceed 255 characters")
        String candidateName,

        @NotBlank(message = "Candidate email is required")
        @Email(message = "Must provide a valid email address")
        @Size(max = 255, message = "Email cannot exceed 255 characters")
        String candidateEmail,

        @Size(max = 50, message = "Phone number cannot exceed 50 characters")
        String candidatePhone,

        @NotBlank(message = "Target job role is required")
        @Size(max = 255, message = "Target role cannot exceed 255 characters")
        String targetRole,

        String summary,

        @NotBlank(message = "Skills are required")
        String skills,

        @Min(value = 0, message = "Experience years must be zero or a positive number")
        int experienceYears,

        @Size(max = 255, message = "Education cannot exceed 255 characters")
        String education
) {
}
