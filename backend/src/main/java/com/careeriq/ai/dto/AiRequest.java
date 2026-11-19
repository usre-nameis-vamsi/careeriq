package com.careeriq.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class AiRequest {

    @NotBlank(message = "Prompt cannot be empty")
    @Size(max = 10000, message = "Prompt cannot exceed 10,000 characters")
    private String prompt;

    private String taskType = "GENERAL";

    @Size(max = 10000, message = "Context cannot exceed 10,000 characters")
    private String context;

    private Float temperature;

    private Integer maxOutputTokens;

    public AiRequest() {
    }

    public AiRequest(String prompt) {
        this.prompt = prompt;
    }

    public AiRequest(String prompt, String taskType, String context) {
        this.prompt = prompt;
        this.taskType = taskType;
        this.context = context;
    }

    public String getPrompt() {
        return prompt;
    }

    public void setPrompt(String prompt) {
        this.prompt = prompt;
    }

    public String getTaskType() {
        return taskType != null ? taskType : "GENERAL";
    }

    public void setTaskType(String taskType) {
        this.taskType = taskType;
    }

    public String getContext() {
        return context;
    }

    public void setContext(String context) {
        this.context = context;
    }

    public Float getTemperature() {
        return temperature;
    }

    public void setTemperature(Float temperature) {
        this.temperature = temperature;
    }

    public Integer getMaxOutputTokens() {
        return maxOutputTokens;
    }

    public void setMaxOutputTokens(Integer maxOutputTokens) {
        this.maxOutputTokens = maxOutputTokens;
    }
}
