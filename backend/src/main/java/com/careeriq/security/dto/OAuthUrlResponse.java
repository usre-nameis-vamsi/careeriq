package com.careeriq.security.dto;

public class OAuthUrlResponse {

    private boolean configured;
    private String provider;
    private String authorizationUrl;
    private String message;

    public OAuthUrlResponse() {
    }

    public OAuthUrlResponse(boolean configured, String provider, String authorizationUrl, String message) {
        this.configured = configured;
        this.provider = provider;
        this.authorizationUrl = authorizationUrl;
        this.message = message;
    }

    public boolean isConfigured() {
        return configured;
    }

    public void setConfigured(boolean configured) {
        this.configured = configured;
    }

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

    public String getAuthorizationUrl() {
        return authorizationUrl;
    }

    public void setAuthorizationUrl(String authorizationUrl) {
        this.authorizationUrl = authorizationUrl;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
