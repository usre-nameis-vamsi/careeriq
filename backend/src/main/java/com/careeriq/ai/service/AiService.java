package com.careeriq.ai.service;

import com.careeriq.ai.dto.AiRequest;
import com.careeriq.ai.dto.AiResponse;
import com.careeriq.ai.dto.AiStatusResponse;

public interface AiService {

    AiStatusResponse getStatus();

    AiStatusResponse validateConnection();

    AiResponse generate(AiRequest request);
}
