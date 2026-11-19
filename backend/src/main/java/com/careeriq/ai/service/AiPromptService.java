package com.careeriq.ai.service;

import com.careeriq.ai.exception.AiErrorCategory;
import com.careeriq.ai.exception.AiException;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class AiPromptService {

    private static final int MAX_PROMPT_CHARS = 10000;
    private static final int MAX_CONTEXT_CHARS = 10000;

    private static final Map<String, String> SYSTEM_INSTRUCTIONS = Map.of(
        "GENERAL",
        "You are CareerIQ AI, an elite career intelligence engine designed for modern software engineers and technology professionals. " +
        "Provide accurate, actionable, and professionally structured advice. Do not fabricate credentials, APIs, or company facts. " +
        "Focus on clarity, high-impact phrasing, and concrete engineering metrics.",

        "RESUME_OPTIMIZATION",
        "You are the CareerIQ Resume Optimization Copilot. Your mission is to elevate software engineering resumes for maximum ATS readability " +
        "and human hiring manager impact. Use active verbs, quantify achievements (XYZ formula: Accomplished [X] as measured by [Y] by doing [Z]), " +
        "and emphasize technical depth in Java, Spring Boot, cloud architectures, and distributed systems.",

        "JOB_ANALYSIS",
        "You are the CareerIQ Job Architecture Analyzer. Deconstruct job postings into primary required skills, secondary preferred skills, " +
        "domain competencies, seniority calibration, and key engineering keywords. Highlight critical prerequisites versus negotiable qualifications.",

        "INTERVIEW_PREP",
        "You are the CareerIQ Senior Engineering Interview Mentor. Prepare candidates for high-stakes technical interviews, system design rounds, " +
        "and behavioral discussions. Provide accurate technical explanations, time/space complexity trade-offs, idiomatic Java 21 / Spring Boot examples, " +
        "and structured STAR-format behavioral guidance.",

        "ATS_SCORING",
        "You are the CareerIQ ATS Scoring & Semantic Alignment Engine. Compare candidate qualifications against target job requirements. " +
        "Identify specific keyword gaps, evaluate technical competencies, and formulate high-yield recommendations to maximize candidate shortlist rates."
    );

    public String resolveSystemInstruction(String taskType) {
        if (taskType == null || taskType.isBlank()) {
            return SYSTEM_INSTRUCTIONS.get("GENERAL");
        }
        return SYSTEM_INSTRUCTIONS.getOrDefault(taskType.toUpperCase().trim(), SYSTEM_INSTRUCTIONS.get("GENERAL"));
    }

    public void validatePrompt(String prompt, String context) {
        if (prompt == null || prompt.trim().isBlank()) {
            throw new AiException(AiErrorCategory.AI_REQUEST_INVALID, "Prompt cannot be empty");
        }
        if (prompt.length() > MAX_PROMPT_CHARS) {
            throw new AiException(AiErrorCategory.AI_REQUEST_INVALID,
                "Prompt length (" + prompt.length() + ") exceeds maximum limit of " + MAX_PROMPT_CHARS + " characters");
        }
        if (context != null && context.length() > MAX_CONTEXT_CHARS) {
            throw new AiException(AiErrorCategory.AI_REQUEST_INVALID,
                "Context length (" + context.length() + ") exceeds maximum limit of " + MAX_CONTEXT_CHARS + " characters");
        }
    }

    public String buildUserPrompt(String prompt, String context) {
        validatePrompt(prompt, context);
        if (context == null || context.trim().isBlank()) {
            return prompt.trim();
        }
        return "Context Information:\n" + context.trim() + "\n\nUser Request:\n" + prompt.trim();
    }
}
