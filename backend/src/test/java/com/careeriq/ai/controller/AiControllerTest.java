package com.careeriq.ai.controller;

import com.careeriq.ai.dto.AiRequest;
import com.careeriq.ai.dto.AiResponse;
import com.careeriq.ai.dto.AiStatusResponse;
import com.careeriq.ai.exception.AiErrorCategory;
import com.careeriq.ai.exception.AiExceptionHandler;
import com.careeriq.ai.exception.AiException;
import com.careeriq.ai.service.AiService;
import com.careeriq.resume.exception.GlobalExceptionHandler;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AiController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({AiExceptionHandler.class, GlobalExceptionHandler.class})
class AiControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private AiService aiService;

    @Test
    @DisplayName("GET /api/ai/status should return 200 and AI status")
    void getStatus_returnsOk() throws Exception {
        AiStatusResponse status = new AiStatusResponse(
            true,
            "gemini-3.5-flash",
            "CONFIGURED_VERIFIED",
            "AQ.Ab...6WQ",
            "Operational"
        );
        when(aiService.getStatus()).thenReturn(status);

        mockMvc.perform(get("/api/ai/status"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.provider").value("Google Gemini"))
            .andExpect(jsonPath("$.configured").value(true))
            .andExpect(jsonPath("$.model").value("gemini-3.5-flash"))
            .andExpect(jsonPath("$.connectionStatus").value("CONFIGURED_VERIFIED"));
    }

    @Test
    @DisplayName("POST /api/ai/validate-connection should return 200 on success")
    void validateConnection_returnsOk() throws Exception {
        AiStatusResponse status = new AiStatusResponse(
            true,
            "gemini-3.5-flash",
            "CONFIGURED_VERIFIED",
            "AQ.Ab...6WQ",
            "Connection verified"
        );
        when(aiService.validateConnection()).thenReturn(status);

        mockMvc.perform(post("/api/ai/validate-connection"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.configured").value(true))
            .andExpect(jsonPath("$.connectionStatus").value("CONFIGURED_VERIFIED"));
    }

    @Test
    @DisplayName("POST /api/ai/generate should return 200 with generated text")
    void generate_validRequest_returnsOk() throws Exception {
        AiRequest request = new AiRequest("Tell me about Java 21 features", "GENERAL", null);
        AiResponse response = new AiResponse(
            "Java 21 brings Virtual Threads, Sequenced Collections, and Record Patterns.",
            "Google Gemini",
            "gemini-3.5-flash",
            350L
        );
        when(aiService.generate(any(AiRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/ai/generate")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.generatedText").value("Java 21 brings Virtual Threads, Sequenced Collections, and Record Patterns."))
            .andExpect(jsonPath("$.provider").value("Google Gemini"))
            .andExpect(jsonPath("$.model").value("gemini-3.5-flash"));
    }

    @Test
    @DisplayName("POST /api/ai/generate with blank prompt should return 400 Bad Request")
    void generate_blankPrompt_returnsBadRequest() throws Exception {
        AiRequest request = new AiRequest("");

        mockMvc.perform(post("/api/ai/generate")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /api/ai/generate when AI_NOT_CONFIGURED should return 503")
    void generate_whenAiNotConfigured_returns503() throws Exception {
        AiRequest request = new AiRequest("Hello");
        when(aiService.generate(any(AiRequest.class)))
            .thenThrow(new AiException(AiErrorCategory.AI_NOT_CONFIGURED, "API key missing"));

        mockMvc.perform(post("/api/ai/generate")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.error").value("AI_NOT_CONFIGURED"))
            .andExpect(jsonPath("$.message").value("API key missing"));
    }

    @Test
    @DisplayName("POST /api/ai/generate when AI_RATE_LIMITED should return 429")
    void generate_whenAiRateLimited_returns429() throws Exception {
        AiRequest request = new AiRequest("Hello");
        when(aiService.generate(any(AiRequest.class)))
            .thenThrow(new AiException(AiErrorCategory.AI_RATE_LIMITED, "Rate limit exceeded"));

        mockMvc.perform(post("/api/ai/generate")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isTooManyRequests())
            .andExpect(jsonPath("$.error").value("AI_RATE_LIMITED"));
    }
}
