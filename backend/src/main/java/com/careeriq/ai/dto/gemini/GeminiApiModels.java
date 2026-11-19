package com.careeriq.ai.dto.gemini;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

public class GeminiApiModels {

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record GenerateRequest(
        List<Content> contents,
        Content systemInstruction,
        GenerationConfig generationConfig
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Content(
        String role,
        List<Part> parts
    ) {
        public static Content user(String text) {
            return new Content("user", List.of(new Part(text)));
        }

        public static Content system(String text) {
            return new Content(null, List.of(new Part(text)));
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Part(
        String text
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record GenerationConfig(
        Float temperature,
        Integer maxOutputTokens,
        Float topP,
        Integer topK
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record GenerateResponse(
        List<Candidate> candidates,
        UsageMetadata usageMetadata,
        PromptFeedback promptFeedback
    ) {
        public String extractFirstText() {
            if (candidates == null || candidates.isEmpty()) {
                return null;
            }
            Candidate candidate = candidates.get(0);
            if (candidate.content == null || candidate.content.parts == null || candidate.content.parts.isEmpty()) {
                return null;
            }
            StringBuilder sb = new StringBuilder();
            for (Part part : candidate.content.parts) {
                if (part.text != null) {
                    sb.append(part.text);
                }
            }
            return sb.toString();
        }

        public String extractFinishReason() {
            if (candidates == null || candidates.isEmpty()) {
                return null;
            }
            return candidates.get(0).finishReason;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Candidate(
        Content content,
        String finishReason,
        Integer index
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record UsageMetadata(
        Integer promptTokenCount,
        Integer candidatesTokenCount,
        Integer totalTokenCount
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PromptFeedback(
        String blockReason
    ) {}
}
