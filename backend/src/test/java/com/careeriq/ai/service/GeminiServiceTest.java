package com.careeriq.ai.service;

import com.careeriq.ai.config.AiProperties;
import com.careeriq.ai.dto.AiRequest;
import com.careeriq.ai.dto.AiResponse;
import com.careeriq.ai.dto.AiStatusResponse;
import com.careeriq.ai.exception.AiErrorCategory;
import com.careeriq.ai.exception.AiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class GeminiServiceTest {

    private AiProperties properties;
    private AiPromptService promptService;
    private RestClient.Builder restClientBuilder;
    private MockRestServiceServer mockServer;
    private GeminiService geminiService;

    @BeforeEach
    void setUp() {
        properties = new AiProperties();
        properties.setApiKey("AQ.Ab8RN6J4apakztsVBNiAIQ-dhVhdGje-tdVERTKif02gSs-6WQ");
        properties.setModel("gemini-3.5-flash");
        properties.setBaseUrl("https://generativelanguage.googleapis.com");

        promptService = new AiPromptService();
        restClientBuilder = RestClient.builder().baseUrl(properties.getBaseUrl());
        mockServer = MockRestServiceServer.bindTo(restClientBuilder).build();
        RestClient restClient = restClientBuilder.build();

        geminiService = new GeminiService(properties, restClient, promptService);
    }

    @Test
    @DisplayName("getStatus should reflect unconfigured status when API key is missing")
    void getStatus_whenNotConfigured_returnsNotConfiguredStatus() {
        AiProperties unconfiguredProps = new AiProperties() {
            @Override
            public String getResolvedApiKey() {
                return null;
            }
        };
        GeminiService unconfiguredService = new GeminiService(unconfiguredProps, restClientBuilder.build(), promptService);

        AiStatusResponse status = unconfiguredService.getStatus();

        assertThat(status.isConfigured()).isFalse();
        assertThat(status.getConnectionStatus()).isEqualTo("NOT_CONFIGURED");
        assertThat(status.getMaskedKey()).isNull();
    }

    @Test
    @DisplayName("getStatus should reflect configured state and mask the key")
    void getStatus_whenConfigured_returnsConfiguredStatus() {
        AiStatusResponse status = geminiService.getStatus();

        assertThat(status.isConfigured()).isTrue();
        assertThat(status.getModel()).isEqualTo("gemini-3.5-flash");
        assertThat(status.getMaskedKey()).contains("...");
    }

    @Test
    @DisplayName("validateConnection should throw AI_NOT_CONFIGURED if API key is not present")
    void validateConnection_whenNotConfigured_throwsAiException() {
        AiProperties unconfiguredProps = new AiProperties() {
            @Override
            public String getResolvedApiKey() {
                return null;
            }
        };
        GeminiService unconfiguredService = new GeminiService(unconfiguredProps, restClientBuilder.build(), promptService);

        assertThatThrownBy(unconfiguredService::validateConnection)
            .isInstanceOf(AiException.class)
            .satisfies(ex -> {
                AiException aiEx = (AiException) ex;
                assertThat(aiEx.getCategory()).isEqualTo(AiErrorCategory.AI_NOT_CONFIGURED);
            });
    }

    @Test
    @DisplayName("validateConnection should succeed when Gemini API returns PONG")
    void validateConnection_whenApiReturnsPong_succeeds() {
        String mockResponseJson = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      { "text": "PONG" }
                    ]
                  }
                }
              ]
            }
            """;

        mockServer.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(header("x-goog-api-key", properties.getResolvedApiKey()))
            .andRespond(withSuccess(mockResponseJson, MediaType.APPLICATION_JSON));

        AiStatusResponse response = geminiService.validateConnection();

        assertThat(response.isConfigured()).isTrue();
        assertThat(response.getConnectionStatus()).isEqualTo("CONFIGURED_VERIFIED");
        mockServer.verify();
    }

    @Test
    @DisplayName("generate should send user prompt and system instruction and return parsed AiResponse")
    void generate_whenValidRequest_returnsAiResponse() {
        String mockResponseJson = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      { "text": "Enhanced resume bullet with measurable impact." }
                    ]
                  },
                  "finishReason": "STOP"
                }
              ],
              "usageMetadata": {
                "promptTokenCount": 24,
                "candidatesTokenCount": 12,
                "totalTokenCount": 36
              }
            }
            """;

        mockServer.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(header("x-goog-api-key", properties.getResolvedApiKey()))
            .andRespond(withSuccess(mockResponseJson, MediaType.APPLICATION_JSON));

        AiRequest request = new AiRequest("Optimized bullet for Java backend role", "RESUME_OPTIMIZATION", "5 yrs experience");
        AiResponse response = geminiService.generate(request);

        assertThat(response.getGeneratedText()).isEqualTo("Enhanced resume bullet with measurable impact.");
        assertThat(response.getProvider()).isEqualTo("Google Gemini");
        assertThat(response.getModel()).isEqualTo("gemini-3.5-flash");
        assertThat(response.getPromptTokens()).isEqualTo(24);
        assertThat(response.getCompletionTokens()).isEqualTo(12);
        assertThat(response.getTotalTokens()).isEqualTo(36);
        assertThat(response.getFinishReason()).isEqualTo("STOP");
        mockServer.verify();
    }

    @Test
    @DisplayName("generate should map 429 to AI_RATE_LIMITED")
    void generate_when429RateLimited_throwsAiRateLimitedException() {
        mockServer.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent"))
            .andExpect(method(HttpMethod.POST))
            .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        AiRequest request = new AiRequest("Test prompt");

        assertThatThrownBy(() -> geminiService.generate(request))
            .isInstanceOf(AiException.class)
            .satisfies(ex -> {
                AiException aiEx = (AiException) ex;
                assertThat(aiEx.getCategory()).isEqualTo(AiErrorCategory.AI_RATE_LIMITED);
            });
    }

    @Test
    @DisplayName("generate should map 401/403 to AI_NOT_CONFIGURED")
    void generate_when401Unauthorized_throwsAiNotConfiguredException() {
        mockServer.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent"))
            .andExpect(method(HttpMethod.POST))
            .andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        AiRequest request = new AiRequest("Test prompt");

        assertThatThrownBy(() -> geminiService.generate(request))
            .isInstanceOf(AiException.class)
            .satisfies(ex -> {
                AiException aiEx = (AiException) ex;
                assertThat(aiEx.getCategory()).isEqualTo(AiErrorCategory.AI_NOT_CONFIGURED);
            });
    }
}
