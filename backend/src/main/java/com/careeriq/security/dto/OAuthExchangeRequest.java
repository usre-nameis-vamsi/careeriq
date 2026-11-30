package com.careeriq.security.dto;

import jakarta.validation.constraints.NotBlank;

public class OAuthExchangeRequest {

    @NotBlank(message = "Authorization code is required")
    private String code;

    @NotBlank(message = "OAuth state parameter is required")
    private String state;

    private String provider;

    public OAuthExchangeRequest() {
    }

    public OAuthExchangeRequest(String code, String state) {
        this.code = code;
        this.state = state;
    }

    public OAuthExchangeRequest(String code, String state, String provider) {
        this.code = code;
        this.state = state;
        this.provider = provider;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }
}
