package com.careeriq.ai.dto;

import java.time.Instant;

public class AiStatusResponse {

    private String provider = "Google Gemini";
    private boolean configured;
    private String model;
    private String connectionStatus; // "CONFIGURED_VERIFIED", "CONFIGURED_NOT_TESTED", "NOT_CONFIGURED", "UNAVAILABLE"
    private Instant lastCheckedAt;
    private String maskedKey;
    private String message;

    public AiStatusResponse() {
    }

    public AiStatusResponse(boolean configured, String model, String connectionStatus, String maskedKey, String message) {
        this.provider = "Google Gemini";
        this.configured = configured;
        this.model = model;
        this.connectionStatus = connectionStatus;
        this.maskedKey = maskedKey;
        this.message = message;
        this.lastCheckedAt = Instant.now();
    }

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

    public boolean isConfigured() {
        return configured;
    }

    public void setConfigured(boolean configured) {
        this.configured = configured;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public String getConnectionStatus() {
        return connectionStatus;
    }

    public void setConnectionStatus(String connectionStatus) {
        this.connectionStatus = connectionStatus;
    }

    public Instant getLastCheckedAt() {
        return lastCheckedAt;
    }

    public void setLastCheckedAt(Instant lastCheckedAt) {
        this.lastCheckedAt = lastCheckedAt;
    }

    public String getMaskedKey() {
        return maskedKey;
    }

    public void setMaskedKey(String maskedKey) {
        this.maskedKey = maskedKey;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
