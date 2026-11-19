package com.careeriq.ai.exception;

public class AiException extends RuntimeException {

    private final AiErrorCategory category;

    public AiException(AiErrorCategory category, String message) {
        super(message);
        this.category = category;
    }

    public AiException(AiErrorCategory category, String message, Throwable cause) {
        super(message, cause);
        this.category = category;
    }

    public AiErrorCategory getCategory() {
        return category;
    }
}
