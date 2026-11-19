package com.careeriq.resume.intelligence.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ResumeEvidenceServiceTest {

    private ResumeEvidenceService evidenceService;

    @BeforeEach
    void setUp() {
        evidenceService = new ResumeEvidenceService();
    }

    @Test
    @DisplayName("verifyDirectEvidence should return true when snippet exists in resume")
    void verifyDirectEvidence_whenSnippetPresent_returnsTrue() {
        String resume = "Experienced Java Engineer with Spring Boot and PostgreSQL microservices.";
        assertThat(evidenceService.verifyDirectEvidence("Spring Boot and PostgreSQL", resume)).isTrue();
    }

    @Test
    @DisplayName("verifyDirectEvidence should return false when snippet is absent")
    void verifyDirectEvidence_whenSnippetAbsent_returnsFalse() {
        String resume = "Experienced Java Engineer with Spring Boot and PostgreSQL microservices.";
        assertThat(evidenceService.verifyDirectEvidence("Kubernetes cluster administration with Go", resume)).isFalse();
    }

    @Test
    @DisplayName("evaluateEvidenceStatus should flag NEEDS_USER_METRICS when rewrite invents metrics")
    void evaluateEvidenceStatus_whenRewriteInventsMetrics_flagsNeedsUserMetrics() {
        String original = "Worked on website and backend APIs.";
        String suggested = "Engineered high-throughput backend APIs, improving throughput by 45% for 100,000 users.";

        String status = evidenceService.evaluateEvidenceStatus(original, suggested);
        assertThat(status).isEqualTo("NEEDS_USER_METRICS");
    }

    @Test
    @DisplayName("evaluateEvidenceStatus should return PRESERVED when rewrite preserves or uses placeholders")
    void evaluateEvidenceStatus_whenRewritePreservesEvidence_returnsPreserved() {
        String original = "Built REST APIs for e-commerce website.";
        String suggested = "Architected RESTful services in Java and Spring Boot, enhancing transactional throughput [insert %].";

        String status = evidenceService.evaluateEvidenceStatus(original, suggested);
        assertThat(status).isEqualTo("PRESERVED");
    }

    @Test
    @DisplayName("validateAndSanitize: Target case from Priority 1 - Corporate Recruitment System, Architected, and transaction handling")
    void validateAndSanitize_whenPriorityOneTargetCase_sanitizesAllUnsupportedClaims() {
        String original = "Developed web application functionality using Java, Spring Boot, HTML/CSS, SQL, REST APIs, and JSON.";
        String suggested = "Architected full-stack web features for a Corporate Recruitment System using Java, Spring Boot, REST APIs, improving transaction handling efficiency by [insert quantifiable outcome, e.g., % faster query performance].";

        ResumeEvidenceService.EvidenceValidationResult result = evidenceService.validateAndSanitize(original, suggested);

        assertThat(result.valid()).isTrue();
        // 1. Role inflation removed: 'Architected' replaced with 'Engineered'
        assertThat(result.sanitizedText()).startsWith("Engineered");
        assertThat(result.sanitizedText()).doesNotContain("Architected");

        // 2. Invented project name removed
        assertThat(result.sanitizedText()).doesNotContain("Corporate Recruitment System");

        // 3. Invented business impact replaced with technical phrasing
        assertThat(result.sanitizedText()).doesNotContain("improving transaction handling efficiency");
        assertThat(result.sanitizedText()).contains("improving application performance and execution efficiency");

        // 4. Legitimate technologies preserved
        assertThat(result.sanitizedText()).contains("Java", "Spring Boot", "REST APIs");

        // 5. Status correctly marks evidence preserved with placeholders
        assertThat(result.evidenceStatus()).isEqualTo("PRESERVED");
        assertThat(result.violations()).hasSize(3);
    }

    @Test
    @DisplayName("validateAndSanitize: Demotes inflated leadership verbs when original has no leadership evidence")
    void validateAndSanitize_whenRoleInflated_demotesToRealisticTechnicalVerb() {
        String original = "Assisted team in developing web features using Java and SQL.";

        // Test Architected -> Engineered
        String sug1 = "Architected scalable backend web features using Java and SQL.";
        assertThat(evidenceService.validateAndSanitize(original, sug1).sanitizedText()).startsWith("Engineered");

        // Test Spearheaded -> Engineered
        String sug2 = "Spearheaded web features using Java and SQL.";
        assertThat(evidenceService.validateAndSanitize(original, sug2).sanitizedText()).startsWith("Engineered");

        // Test Orchestrated -> Implemented
        String sug3 = "Orchestrated backend web features using Java and SQL.";
        assertThat(evidenceService.validateAndSanitize(original, sug3).sanitizedText()).startsWith("Implemented");

        // Test Directed -> Implemented
        String sug4 = "Directed development of web features using Java and SQL.";
        assertThat(evidenceService.validateAndSanitize(original, sug4).sanitizedText()).startsWith("Implemented");

        // Test Supervised -> Coordinated
        String sug5 = "Supervised development of web features using Java and SQL.";
        assertThat(evidenceService.validateAndSanitize(original, sug5).sanitizedText()).startsWith("Coordinated");
    }

    @Test
    @DisplayName("validateAndSanitize: Preserves leadership verb when original explicitly established leadership")
    void validateAndSanitize_whenOriginalHadLeadership_permitsLeadershipVerb() {
        String original = "Served as Lead Architect directing software design in Java.";
        String suggested = "Architected distributed software in Java, maintaining high availability.";

        ResumeEvidenceService.EvidenceValidationResult result = evidenceService.validateAndSanitize(original, suggested);
        assertThat(result.valid()).isTrue();
        assertThat(result.sanitizedText()).startsWith("Architected");
    }

    @Test
    @DisplayName("validateAndSanitize: Converts invented hardcoded percentages to placeholders")
    void validateAndSanitize_whenInventedPercentage_convertsToPlaceholder() {
        String original = "Implemented database queries using SQL and PostgreSQL.";
        String suggested = "Optimized relational queries using SQL and PostgreSQL, reducing latency by 45%.";

        ResumeEvidenceService.EvidenceValidationResult result = evidenceService.validateAndSanitize(original, suggested);
        assertThat(result.valid()).isTrue();
        assertThat(result.sanitizedText()).contains("[insert %, e.g., 45%]");
        assertThat(result.evidenceStatus()).isEqualTo("NEEDS_USER_METRICS");
        assertThat(result.violations()).anyMatch(v -> v.contains("45%"));
    }

    @Test
    @DisplayName("validateAndSanitize: Converts invented financial figures to placeholders")
    void validateAndSanitize_whenInventedFinancialFigure_convertsToPlaceholder() {
        String original = "Maintained AWS cloud infrastructure using Terraform.";
        String suggested = "Maintained AWS cloud infrastructure using Terraform, cutting annual cloud expenses by $250k.";

        ResumeEvidenceService.EvidenceValidationResult result = evidenceService.validateAndSanitize(original, suggested);
        assertThat(result.valid()).isTrue();
        assertThat(result.sanitizedText()).contains("[insert financial figure, e.g., $250k]");
        assertThat(result.evidenceStatus()).isEqualTo("NEEDS_USER_METRICS");
        assertThat(result.violations()).anyMatch(v -> v.contains("$250k"));
    }

    @Test
    @DisplayName("validateAndSanitize: Preserves verified metrics when present in original text")
    void validateAndSanitize_whenOriginalHadMetrics_preservesThemWithoutPlaceholder() {
        String original = "Refactored SQL queries, reducing latency by 30% across database tables.";
        String suggested = "Refactored relational SQL queries, reducing latency by 30% across database tables.";

        ResumeEvidenceService.EvidenceValidationResult result = evidenceService.validateAndSanitize(original, suggested);
        assertThat(result.valid()).isTrue();
        assertThat(result.sanitizedText()).contains("30%");
        assertThat(result.sanitizedText()).doesNotContain("[insert");
        assertThat(result.evidenceStatus()).isEqualTo("PRESERVED");
        assertThat(result.violations()).isEmpty();
    }

    @Test
    @DisplayName("validateAndSanitize: Rejects complete domain hallucination when suggestion shares zero technical concepts")
    void validateAndSanitize_whenCompleteDomainDisconnect_rejectsSuggestion() {
        String original = "Designed responsive user interfaces using HTML, CSS, and JavaScript.";
        String suggested = "Configured Kubernetes cluster topologies and wrote Prometheus monitoring daemons in Rust.";

        ResumeEvidenceService.EvidenceValidationResult result = evidenceService.validateAndSanitize(original, suggested);
        assertThat(result.valid()).isFalse();
        assertThat(result.evidenceStatus()).isEqualTo("UNSUPPORTED_REJECTED");
        assertThat(result.rejectionReason()).contains("Suggestion has no substantive relationship to original experience.");
    }

    @Test
    @DisplayName("validateAndSanitize: Preserves legitimate technologies and outputs PRESERVED when valid")
    void validateAndSanitize_preservesLegitimateTechnologies() {
        String original = "Developed web application functionality using Java, Spring Boot, HTML/CSS, SQL, REST APIs, and JSON.";
        String suggested = "Engineered web application functionality using Java, Spring Boot, SQL, and REST APIs.";

        ResumeEvidenceService.EvidenceValidationResult result = evidenceService.validateAndSanitize(original, suggested);
        assertThat(result.valid()).isTrue();
        assertThat(result.violations()).isEmpty();
        assertThat(result.evidenceStatus()).isEqualTo("PRESERVED");
        assertThat(result.sanitizedText()).contains("Java", "Spring Boot", "SQL", "REST APIs");
    }
}
