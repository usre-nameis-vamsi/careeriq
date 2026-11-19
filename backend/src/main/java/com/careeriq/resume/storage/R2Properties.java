package com.careeriq.resume.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.Locale;

@Configuration
@ConfigurationProperties(prefix = "app.r2")
public class R2Properties {

    private boolean enabled = true;
    private String accountId = "";
    private String accessKeyId = "";
    private String secretAccessKey = "";
    private String bucketName = "";
    private String endpoint = "";

    public boolean isConfigured() {
        if (!enabled) {
            return false;
        }
        boolean hasAccessKey = accessKeyId != null && !accessKeyId.trim().isEmpty();
        boolean hasSecretKey = secretAccessKey != null && !secretAccessKey.trim().isEmpty();
        boolean hasBucket = bucketName != null && !bucketName.trim().isEmpty();
        boolean hasEndpointOrAccount = (endpoint != null && !endpoint.trim().isEmpty())
                || (accountId != null && !accountId.trim().isEmpty());

        return hasAccessKey && hasSecretKey && hasBucket && hasEndpointOrAccount;
    }

    public String resolveEndpoint() {
        if (endpoint != null && !endpoint.trim().isEmpty()) {
            return endpoint.trim();
        }
        if (accountId != null && !accountId.trim().isEmpty()) {
            return "https://" + accountId.trim() + ".r2.cloudflarestorage.com";
        }
        return "";
    }

    public String getMaskedAccessKeyId() {
        if (accessKeyId == null || accessKeyId.trim().isEmpty()) {
            return "NOT_SET";
        }
        String trimmed = accessKeyId.trim();
        if (trimmed.length() <= 6) {
            return "******";
        }
        return trimmed.substring(0, 4) + "..." + trimmed.substring(trimmed.length() - 2);
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getAccountId() {
        return accountId;
    }

    public void setAccountId(String accountId) {
        this.accountId = accountId != null ? accountId.trim() : "";
    }

    public String getAccessKeyId() {
        return accessKeyId;
    }

    public void setAccessKeyId(String accessKeyId) {
        this.accessKeyId = accessKeyId != null ? accessKeyId.trim() : "";
    }

    public String getSecretAccessKey() {
        return secretAccessKey;
    }

    public void setSecretAccessKey(String secretAccessKey) {
        this.secretAccessKey = secretAccessKey != null ? secretAccessKey.trim() : "";
    }

    public String getBucketName() {
        return bucketName;
    }

    public void setBucketName(String bucketName) {
        this.bucketName = bucketName != null ? bucketName.trim() : "";
    }

    public String getEndpoint() {
        return endpoint;
    }

    public void setEndpoint(String endpoint) {
        this.endpoint = endpoint != null ? endpoint.trim() : "";
    }
}
