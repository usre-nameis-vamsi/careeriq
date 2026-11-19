package com.careeriq.job.provider;

import java.time.Instant;
import java.util.List;

public record JobProviderStatus(
        String providerId,
        String providerName,
        boolean configured,
        String status, // AVAILABLE, NOT_CONFIGURED, RATE_LIMITED, ERROR, DISABLED
        String message,
        boolean requiresApiKey,
        List<String> missingCredentials,
        Instant lastCheckedAt,
        Instant lastSuccessfulConnection,
        Instant lastFailureTime,
        Integer httpStatus,
        String errorCategory // NONE, TIMEOUT, HTTP_ERROR, UNCONFIGURED, DISABLED, PARSE_ERROR, NETWORK_ERROR
) {
    public JobProviderStatus(
            String providerId,
            String providerName,
            boolean configured,
            String status,
            String message,
            boolean requiresApiKey,
            List<String> missingCredentials,
            Instant lastCheckedAt) {
        this(providerId, providerName, configured, status, message, requiresApiKey, missingCredentials, lastCheckedAt,
                "AVAILABLE".equals(status) ? lastCheckedAt : null,
                "ERROR".equals(status) ? lastCheckedAt : null,
                "AVAILABLE".equals(status) ? 200 : null,
                "AVAILABLE".equals(status) ? "NONE" : ("NOT_CONFIGURED".equals(status) ? "UNCONFIGURED" : "ERROR"));
    }
}
