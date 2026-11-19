package com.careeriq.resume.intelligence.service;

import com.careeriq.resume.intelligence.dto.AtsDimensionScore;
import com.careeriq.resume.intelligence.dto.AtsScoreBreakdownDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ResumeScoringServiceTest {

    private ResumeScoringService scoringService;

    @BeforeEach
    void setUp() {
        scoringService = new ResumeScoringService();
    }

    @Test
    @DisplayName("computeAtsBreakdown should accurately calculate 6 dimensions summing to 100% weights")
    void computeAtsBreakdown_calculatesWeightsAndPoints() {
        ResumeScoringService.DimensionInputs inputs = new ResumeScoringService.DimensionInputs(
                90, List.of("Standard sections"), List.of(),
                80, List.of("Java, Spring Boot"), List.of("Add Kafka"),
                75, List.of("High density"), List.of("Add cloud terms"),
                85, List.of("Progression documented"), List.of(),
                90, List.of("B.S. in Computer Science"), List.of(),
                80, List.of("Action phrasing"), List.of("Quantify with STAR")
        );

        AtsScoreBreakdownDto breakdown = scoringService.computeAtsBreakdown(inputs);

        assertThat(breakdown.dimensions()).hasSize(6);

        double totalWeight = breakdown.dimensions().stream()
                .mapToDouble(AtsDimensionScore::weight)
                .sum();
        assertThat(totalWeight).isEqualTo(1.0);

        // Check overall score is between 0 and 100
        assertThat(breakdown.overallScore()).isGreaterThanOrEqualTo(0).isLessThanOrEqualTo(100);

        // Verify methodology label and disclaimer
        assertThat(breakdown.methodologyLabel()).isEqualTo("CareerIQ ATS Compatibility Estimate");
        assertThat(breakdown.disclaimer()).contains("estimated assessment");
    }
}
