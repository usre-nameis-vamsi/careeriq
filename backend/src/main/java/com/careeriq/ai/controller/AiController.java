package com.careeriq.ai.controller;

import com.careeriq.ai.dto.AiRequest;
import com.careeriq.ai.dto.AiResponse;
import com.careeriq.ai.dto.AiStatusResponse;
import com.careeriq.ai.service.AiService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    private static final Logger log = LoggerFactory.getLogger(AiController.class);

    private final AiService aiService;

    public AiController(AiService aiService) {
        this.aiService = aiService;
    }

    /**
     * Get the current status of the AI service, model, and connectivity.
     */
    @GetMapping("/status")
    public ResponseEntity<AiStatusResponse> getStatus() {
        log.debug("Received request for AI status");
        AiStatusResponse status = aiService.getStatus();
        return ResponseEntity.ok(status);
    }

    /**
     * Perform an active connection test against the Gemini API using a minimal test prompt.
     */
    @PostMapping("/validate-connection")
    public ResponseEntity<AiStatusResponse> validateConnection() {
        log.info("Received request to validate Gemini AI connection");
        AiStatusResponse status = aiService.validateConnection();
        return ResponseEntity.ok(status);
    }

    /**
     * Execute a prompt generation request using Google Gemini.
     */
    @PostMapping("/generate")
    public ResponseEntity<AiResponse> generate(@Valid @RequestBody AiRequest request) {
        log.info("Received AI generate request for taskType: {}", request.getTaskType());
        AiResponse response = aiService.generate(request);
        return ResponseEntity.ok(response);
    }
}
