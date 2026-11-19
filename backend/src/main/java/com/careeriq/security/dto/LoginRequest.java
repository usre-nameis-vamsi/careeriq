package com.careeriq.security.dto;

import jakarta.validation.constraints.NotBlank;

public class LoginRequest {

    private String email;
    private String identifier;

    @NotBlank(message = "Password is required")
    private String password;

    private boolean rememberMe = false;

    public LoginRequest() {
    }

    public LoginRequest(String email, String password) {
        this.email = email;
        this.identifier = email;
        this.password = password;
    }

    public LoginRequest(String identifier, String password, boolean rememberMe) {
        this.identifier = identifier;
        this.email = identifier;
        this.password = password;
        this.rememberMe = rememberMe;
    }

    /**
     * Resolves the login identifier (either identifier field or email field)
     */
    public String getResolvedIdentifier() {
        if (identifier != null && !identifier.isBlank()) {
            return identifier.trim();
        }
        if (email != null && !email.isBlank()) {
            return email.trim();
        }
        return "";
    }

    public String getEmail() {
        return email != null ? email : identifier;
    }

    public void setEmail(String email) {
        this.email = email;
        if (this.identifier == null) {
            this.identifier = email;
        }
    }

    public String getIdentifier() {
        return identifier != null ? identifier : email;
    }

    public void setIdentifier(String identifier) {
        this.identifier = identifier;
        if (this.email == null) {
            this.email = identifier;
        }
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public boolean isRememberMe() {
        return rememberMe;
    }

    public void setRememberMe(boolean rememberMe) {
        this.rememberMe = rememberMe;
    }
}
