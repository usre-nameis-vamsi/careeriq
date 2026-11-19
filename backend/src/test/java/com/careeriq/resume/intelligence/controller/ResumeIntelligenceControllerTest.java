package com.careeriq.resume.intelligence.controller;

import com.careeriq.ai.exception.AiExceptionHandler;
import com.careeriq.resume.exception.GlobalExceptionHandler;
import com.careeriq.resume.intelligence.dto.*;
import com.careeriq.resume.intelligence.service.ResumeIntelligenceService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ResumeIntelligenceController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({AiExceptionHandler.class, GlobalExceptionHandler.class})
class ResumeIntelligenceControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private ResumeIntelligenceService intelligenceService;

    @Test
    @DisplayName("GET /api/resumes/{id}/intelligence should return summary")
    void getResumeSummary_returnsOk() throws Exception {
        ResumeIntelligenceSummaryDto summary = new ResumeIntelligenceSummaryDto(
                1L, "Senior Resume", "Alex", "Java Engineer", "COMPLETED", true, 85, null, 2, 1, Instant.now(), List.of("Java", "Spring Boot")
        );
        when(intelligenceService.getResumeSummary(1L)).thenReturn(summary);

        mockMvc.perform(get("/api/resumes/1/intelligence"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumeId").value(1))
                .andExpect(jsonPath("$.candidateName").value("Alex"))
                .andExpect(jsonPath("$.latestOverallAtsScore").value(85));
    }

    @Test
    @DisplayName("POST /api/resumes/{id}/analyze should trigger analysis and return 200")
    void analyzeResume_returnsOk() throws Exception {
        AtsScoreBreakdownDto breakdown = new AtsScoreBreakdownDto(
                82, "1.0.0", AtsScoreBreakdownDto.METHODOLOGY_LABEL, AtsScoreBreakdownDto.DISCLAIMER, List.of(), List.of("Strong skills"), List.of()
        );
        ResumeAnalysisResponse response = new ResumeAnalysisResponse(
                10L, 1L, "GENERAL", "COMPLETED", 82, breakdown, null, List.of(), List.of(), null, List.of(), Instant.now()
        );
        when(intelligenceService.analyzeResume(eq(1L), any(ResumeAnalysisRequest.class))).thenReturn(response);

        ResumeAnalysisRequest req = new ResumeAnalysisRequest("GENERAL", "Backend Engineer", null, null);

        mockMvc.perform(post("/api/resumes/1/analyze")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.overallAtsScore").value(82));
    }

    @Test
    @DisplayName("POST /api/resumes/{id}/optimize/{suggestionId}/accept should accept suggestion")
    void acceptOptimization_returnsOk() throws Exception {
        OptimizationSuggestionDto accepted = new OptimizationSuggestionDto(
                5L, 1L, "EXPERIENCE", "Old bullet", "New optimized bullet", "Active verbs", List.of("Java"), "PRESERVED", "ACCEPTED", Instant.now()
        );
        when(intelligenceService.acceptOptimization(1L, 5L)).thenReturn(accepted);

        mockMvc.perform(post("/api/resumes/1/optimize/5/accept"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.status").value("ACCEPTED"));
    }
}
