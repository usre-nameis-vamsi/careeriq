package com.careeriq.ai.dto;

import com.careeriq.ai.exception.AiErrorCategory;

import java.time.Instant;

public class AiErrorResponse {

    private AiErrorCategory error;
    private String message;
    private Instant timestamp;

    public AiErrorResponse() {
        this.timestamp = Instant.now();
    }

    public AiErrorResponse(AiErrorCategory error, String message) {
        this.error = error;
        this.message = message;
        this.timestamp = Instant.now();
    }

    public AiErrorCategory getError() {
        return error;
    }

    public void setError(AiErrorCategory error) {
        this.error = error;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }
}
