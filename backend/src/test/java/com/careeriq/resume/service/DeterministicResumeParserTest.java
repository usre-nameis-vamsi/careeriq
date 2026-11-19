package com.careeriq.resume.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DeterministicResumeParserTest {

    private DeterministicResumeParser parser;

    @BeforeEach
    void setUp() {
        parser = new DeterministicResumeParser();
    }

    @Test
    @DisplayName("Should parse email, phone, experience, skills, and target role from text")
    void shouldParseCandidateDetails() {
        String text = """
                Alex Mercer
                alex.mercer@example.com | (555) 234-5678 | San Francisco, CA

                Professional Summary:
                Senior Backend Engineer with 8 years of experience building high-throughput microservices using Spring Boot and PostgreSQL.

                Core Skills:
                Java 21, Spring Boot, Spring Data JPA, Hibernate, PostgreSQL, Docker, Kubernetes, AWS, REST, TypeScript, Angular

                Education:
                Master of Science in Computer Science, University of California, Berkeley
                """;

        DeterministicResumeParser.ParsedCandidateData parsed = parser.parse(text, "Alex_Mercer_CV.pdf");

        assertEquals("alex.mercer@example.com", parsed.candidateEmail());
        assertEquals("(555) 234-5678", parsed.candidatePhone());
        assertEquals(8, parsed.experienceYears());
        assertTrue(parsed.skills().contains("Java"));
        assertTrue(parsed.skills().contains("Spring Boot"));
        assertTrue(parsed.skills().contains("PostgreSQL"));
        assertTrue(parsed.skills().contains("Docker"));
        assertTrue(parsed.education().contains("Master of Science") || parsed.education().contains("Computer Science"));
        assertEquals("Alex Mercer", parsed.candidateName());
    }

    @Test
    @DisplayName("Should handle empty text gracefully with fallback values")
    void shouldHandleEmptyTextGracefully() {
        DeterministicResumeParser.ParsedCandidateData parsed = parser.parse("", "John_Doe_Resume.pdf");

        assertNotNull(parsed);
        assertEquals("John Doe", parsed.candidateName());
        assertEquals("", parsed.candidateEmail());
        assertEquals(0, parsed.experienceYears());
        assertFalse(parsed.targetRole().isBlank());
    }
}
