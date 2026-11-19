package com.careeriq.ai.exception;

import com.careeriq.ai.dto.AiErrorResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class AiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(AiExceptionHandler.class);

    @ExceptionHandler(AiException.class)
    public ResponseEntity<AiErrorResponse> handleAiException(AiException ex) {
        log.warn("AI service exception [{}]: {}", ex.getCategory(), ex.getMessage());

        HttpStatus status;
        switch (ex.getCategory()) {
            case AI_NOT_CONFIGURED:
                status = HttpStatus.SERVICE_UNAVAILABLE;
                break;
            case AI_RATE_LIMITED:
            case AI_QUOTA_EXCEEDED:
                status = HttpStatus.TOO_MANY_REQUESTS;
                break;
            case AI_REQUEST_TIMEOUT:
                status = HttpStatus.GATEWAY_TIMEOUT;
                break;
            case AI_REQUEST_INVALID:
                status = HttpStatus.BAD_REQUEST;
                break;
            case AI_PROVIDER_UNAVAILABLE:
            case AI_RESPONSE_INVALID:
                status = HttpStatus.BAD_GATEWAY;
                break;
            default:
                status = HttpStatus.INTERNAL_SERVER_ERROR;
                break;
        }

        AiErrorResponse errorResponse = new AiErrorResponse(ex.getCategory(), ex.getMessage());
        return ResponseEntity.status(status).body(errorResponse);
    }
}
