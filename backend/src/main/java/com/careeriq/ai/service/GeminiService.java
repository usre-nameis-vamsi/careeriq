package com.careeriq.ai.service;

import com.careeriq.ai.config.AiProperties;
import com.careeriq.ai.dto.AiRequest;
import com.careeriq.ai.dto.AiResponse;
import com.careeriq.ai.dto.AiStatusResponse;
import com.careeriq.ai.dto.gemini.GeminiApiModels;
import com.careeriq.ai.exception.AiErrorCategory;
import com.careeriq.ai.exception.AiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.List;

@Service
public class GeminiService implements AiService {

    private static final Logger log = LoggerFactory.getLogger(GeminiService.class);

    private final AiProperties properties;
    private final RestClient restClient;
    private final AiPromptService promptService;

    public enum ConnectionState {
        NOT_CONFIGURED,
        CONFIGURED_NOT_TESTED,
        CONFIGURED_VERIFIED,
        UNAVAILABLE
    }

    private volatile ConnectionState connectionState = ConnectionState.CONFIGURED_NOT_TESTED;
    private volatile Instant lastTestedAt;
    private volatile String lastErrorMessage;

    public GeminiService(AiProperties properties,
                         RestClient geminiRestClient,
                         AiPromptService promptService) {
        this.properties = properties;
        this.restClient = geminiRestClient;
        this.promptService = promptService;
    }

    @Override
    public AiStatusResponse getStatus() {
        if (!properties.isConfigured()) {
            return new AiStatusResponse(
                false,
                properties.getModel(),
                ConnectionState.NOT_CONFIGURED.name(),
                null,
                "Google Gemini API key is not configured. Please set the GEMINI_API_KEY environment variable."
            );
        }

        String stateName = connectionState.name();
        String msg;
        switch (connectionState) {
            case CONFIGURED_VERIFIED -> msg = "Google Gemini API connection verified and operational.";
            case UNAVAILABLE -> msg = (lastErrorMessage != null)
                ? "Last connection check failed: " + lastErrorMessage
                : "Google Gemini API is currently unavailable.";
            default -> msg = "Google Gemini API key is configured. Run connection validation to test live connectivity.";
        }

        AiStatusResponse response = new AiStatusResponse(
            true,
            properties.getModel(),
            stateName,
            properties.getMaskedApiKey(),
            msg
        );
        response.setLastCheckedAt(lastTestedAt);
        return response;
    }

    @Override
    public AiStatusResponse validateConnection() {
        if (!properties.isConfigured()) {
            this.connectionState = ConnectionState.NOT_CONFIGURED;
            throw new AiException(
                AiErrorCategory.AI_NOT_CONFIGURED,
                "Cannot validate connection: GEMINI_API_KEY is not configured on the backend."
            );
        }

        log.info("Executing Gemini connection check with model: {}", properties.getModel());

        try {
            // Fixed minimal test prompt
            GeminiApiModels.GenerateRequest requestBody = new GeminiApiModels.GenerateRequest(
                List.of(GeminiApiModels.Content.user("Respond with exactly: PONG")),
                null,
                new GeminiApiModels.GenerationConfig(0.0f, 10, 0.95f, 40)
            );

            GeminiApiModels.GenerateResponse apiResponse = callGeminiApi(properties.getModel(), requestBody, 0);

            String text = apiResponse != null ? apiResponse.extractFirstText() : null;
            if (text == null || text.isBlank()) {
                this.connectionState = ConnectionState.UNAVAILABLE;
                this.lastErrorMessage = "Provider returned an empty response during ping test.";
                this.lastTestedAt = Instant.now();
                throw new AiException(
                    AiErrorCategory.AI_RESPONSE_INVALID,
                    "Gemini API returned an empty response payload during connection verification."
                );
            }

            this.connectionState = ConnectionState.CONFIGURED_VERIFIED;
            this.lastTestedAt = Instant.now();
            this.lastErrorMessage = null;
            log.info("Gemini connection test successful with model {}", properties.getModel());

            return new AiStatusResponse(
                true,
                properties.getModel(),
                ConnectionState.CONFIGURED_VERIFIED.name(),
                properties.getMaskedApiKey(),
                "Connection to Google Gemini API verified successfully."
            );

        } catch (AiException e) {
            this.connectionState = ConnectionState.UNAVAILABLE;
            this.lastTestedAt = Instant.now();
            this.lastErrorMessage = e.getMessage();
            throw e;
        } catch (Exception e) {
            this.connectionState = ConnectionState.UNAVAILABLE;
            this.lastTestedAt = Instant.now();
            this.lastErrorMessage = "Network connection failed: " + e.getMessage();
            throw new AiException(
                AiErrorCategory.AI_PROVIDER_UNAVAILABLE,
                "Failed to reach Google Gemini API: " + e.getMessage(),
                e
            );
        }
    }

    @Override
    public AiResponse generate(AiRequest request) {
        if (!properties.isConfigured()) {
            throw new AiException(
                AiErrorCategory.AI_NOT_CONFIGURED,
                "Gemini AI features are not configured. Please set the GEMINI_API_KEY environment variable on the server."
            );
        }

        String userPrompt = promptService.buildUserPrompt(request.getPrompt(), request.getContext());
        String systemInstruction = promptService.resolveSystemInstruction(request.getTaskType());

        float temp = request.getTemperature() != null ? request.getTemperature() : properties.getTemperature();
        int maxTokens = request.getMaxOutputTokens() != null ? request.getMaxOutputTokens() : properties.getMaxTokens();

        GeminiApiModels.GenerateRequest requestBody = new GeminiApiModels.GenerateRequest(
            List.of(GeminiApiModels.Content.user(userPrompt)),
            GeminiApiModels.Content.system(systemInstruction),
            new GeminiApiModels.GenerationConfig(temp, maxTokens, 0.95f, 40)
        );

        long start = System.currentTimeMillis();
        GeminiApiModels.GenerateResponse apiResponse = callGeminiApi(properties.getModel(), requestBody, 1);
        long duration = System.currentTimeMillis() - start;

        if (apiResponse == null) {
            throw new AiException(AiErrorCategory.AI_RESPONSE_INVALID, "No response returned from Gemini API.");
        }

        String generatedText = apiResponse.extractFirstText();
        if (generatedText == null || generatedText.trim().isBlank()) {
            if (apiResponse.promptFeedback() != null && apiResponse.promptFeedback().blockReason() != null) {
                throw new AiException(
                    AiErrorCategory.AI_RESPONSE_INVALID,
                    "Content generation was blocked by safety policy: " + apiResponse.promptFeedback().blockReason()
                );
            }
            throw new AiException(AiErrorCategory.AI_RESPONSE_INVALID, "Gemini returned an empty completion.");
        }

        AiResponse response = new AiResponse(
            generatedText.trim(),
            "Google Gemini",
            properties.getModel(),
            duration
        );

        if (apiResponse.usageMetadata() != null) {
            response.setPromptTokens(apiResponse.usageMetadata().promptTokenCount());
            response.setCompletionTokens(apiResponse.usageMetadata().candidatesTokenCount());
            response.setTotalTokens(apiResponse.usageMetadata().totalTokenCount());
        }
        response.setFinishReason(apiResponse.extractFinishReason());

        return response;
    }

    private GeminiApiModels.GenerateResponse callGeminiApi(String model,
                                                          GeminiApiModels.GenerateRequest requestBody,
                                                          int maxRetries) {
        String apiKey = properties.getResolvedApiKey();
        String path = "/v1beta/models/" + model + ":generateContent";

        int attempt = 0;
        while (true) {
            try {
                return restClient.post()
                    .uri(path)
                    .header("x-goog-api-key", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(requestBody)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (req, resp) -> {
                        int code = resp.getStatusCode().value();
                        if (code == 429) {
                            throw new AiException(
                                AiErrorCategory.AI_RATE_LIMITED,
                                "Gemini API rate limit or quota exceeded. Please wait a moment and try again."
                            );
                        } else if (code == 401 || code == 403) {
                            throw new AiException(
                                AiErrorCategory.AI_NOT_CONFIGURED,
                                "Authentication failed with Google Gemini API. Please check your GEMINI_API_KEY."
                            );
                        } else if (code == 404) {
                            throw new AiException(
                                AiErrorCategory.AI_REQUEST_INVALID,
                                "The requested Gemini model (" + model + ") was not found or is unavailable."
                            );
                        } else if (code >= 500) {
                            throw new HttpServerErrorException(resp.getStatusCode(), "Gemini server error: " + resp.getStatusText());
                        } else {
                            throw new HttpClientErrorException(resp.getStatusCode(), "Gemini client error: " + resp.getStatusText());
                        }
                    })
                    .body(GeminiApiModels.GenerateResponse.class);

            } catch (AiException e) {
                // Do not retry client/rate-limit/auth errors
                throw e;
            } catch (HttpServerErrorException | ResourceAccessException e) {
                attempt++;
                if (attempt > maxRetries) {
                    if (e instanceof ResourceAccessException) {
                        throw new AiException(
                            AiErrorCategory.AI_REQUEST_TIMEOUT,
                            "Request to Gemini API timed out after " + properties.getReadTimeoutMs() + "ms",
                            e
                        );
                    }
                    throw new AiException(
                        AiErrorCategory.AI_PROVIDER_UNAVAILABLE,
                        "Google Gemini service is temporarily unavailable. Please retry later.",
                        e
                    );
                }
                log.warn("Transient failure calling Gemini API (attempt {}/{}). Retrying...", attempt, maxRetries);
                try {
                    Thread.sleep(500L * attempt);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new AiException(AiErrorCategory.AI_PROVIDER_UNAVAILABLE, "Operation interrupted", ie);
                }
            } catch (Exception e) {
                String sanitizedMsg = sanitizeErrorMessage(e.getMessage());
                log.error("Unexpected error calling Gemini API: {}", sanitizedMsg, e);
                throw new AiException(
                    AiErrorCategory.AI_PROVIDER_UNAVAILABLE,
                    "Failed to communicate with Google Gemini API: " + sanitizedMsg,
                    e
                );
            }
        }
    }

    private String sanitizeErrorMessage(String msg) {
        if (msg == null) return "Unknown error";
        String key = properties.getResolvedApiKey();
        if (key != null && !key.isBlank()) {
            return msg.replace(key, "********");
        }
        return msg;
    }
}
