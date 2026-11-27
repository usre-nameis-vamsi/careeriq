package com.careeriq.security.dto;

public class OAuthStatusResponse {

    private boolean googleConfigured;
    private boolean githubConfigured;

    public OAuthStatusResponse() {
    }

    public OAuthStatusResponse(boolean googleConfigured, boolean githubConfigured) {
        this.googleConfigured = googleConfigured;
        this.githubConfigured = githubConfigured;
    }

    public boolean isGoogleConfigured() {
        return googleConfigured;
    }

    public void setGoogleConfigured(boolean googleConfigured) {
        this.googleConfigured = googleConfigured;
    }

    public boolean isGithubConfigured() {
        return githubConfigured;
    }

    public void setGithubConfigured(boolean githubConfigured) {
        this.githubConfigured = githubConfigured;
    }
}
