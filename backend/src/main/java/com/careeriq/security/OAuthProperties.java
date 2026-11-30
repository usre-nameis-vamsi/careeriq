package com.careeriq.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "app.oauth")
public class OAuthProperties {

    private String redirectBaseUri = "http://localhost:4200";
    private ProviderConfig google = new ProviderConfig();
    private ProviderConfig github = new ProviderConfig();

    public String getRedirectBaseUri() {
        return redirectBaseUri;
    }

    public void setRedirectBaseUri(String redirectBaseUri) {
        this.redirectBaseUri = redirectBaseUri != null && !redirectBaseUri.isBlank()
                ? redirectBaseUri.replaceAll("/+$", "")
                : "http://localhost:4200";
    }

    public ProviderConfig getGoogle() {
        return google;
    }

    public void setGoogle(ProviderConfig google) {
        this.google = google;
    }

    public ProviderConfig getGithub() {
        return github;
    }

    public void setGithub(ProviderConfig github) {
        this.github = github;
    }

    public static class ProviderConfig {
        private boolean enabled = true;
        private String clientId = "";
        private String clientSecret = "";

        public boolean isConfigured() {
            return enabled
                    && clientId != null && !clientId.isBlank() && !clientId.equalsIgnoreCase("your_google_client_id_here") && !clientId.equalsIgnoreCase("your_github_client_id_here")
                    && clientSecret != null && !clientSecret.isBlank() && !clientSecret.equalsIgnoreCase("your_google_client_secret_here") && !clientSecret.equalsIgnoreCase("your_github_client_secret_here");
        }

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getClientId() {
            return clientId != null ? clientId.trim() : "";
        }

        public void setClientId(String clientId) {
            this.clientId = clientId;
        }

        public String getClientSecret() {
            return clientSecret != null ? clientSecret.trim() : "";
        }

        public void setClientSecret(String clientSecret) {
            this.clientSecret = clientSecret;
        }
    }
}
