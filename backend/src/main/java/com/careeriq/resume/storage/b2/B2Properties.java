package com.careeriq.resume.storage.b2;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration properties for Backblaze B2 S3-compatible cloud object storage.
 * Binds properties under prefix 'app.b2' and maps to standard B2 environment variables:
 * - B2_ENDPOINT
 * - B2_REGION
 * - B2_BUCKET
 * - B2_KEY_ID
 * - B2_APPLICATION_KEY
 */
@Configuration
@ConfigurationProperties(prefix = "app.b2")
public class B2Properties {

    private boolean enabled = true;
    private String endpoint = "https://s3.us-east-005.backblazeb2.com";
    private String region = "us-east-005";
    private String bucket = "careeriq-private-storage-2026";
    private String keyId = "";
    private String applicationKey = "";

    @Value("${app.upload.max-file-size-bytes:5242880}")
    private long maxFileSizeBytes = 5242880;

    public boolean isConfigured() {
        if (!enabled) {
            return false;
        }
        boolean hasEndpoint = endpoint != null && !endpoint.trim().isEmpty();
        boolean hasRegion = region != null && !region.trim().isEmpty();
        boolean hasBucket = bucket != null && !bucket.trim().isEmpty();
        boolean hasKeyId = keyId != null && !keyId.trim().isEmpty();
        boolean hasApplicationKey = applicationKey != null && !applicationKey.trim().isEmpty();

        return hasEndpoint && hasRegion && hasBucket && hasKeyId && hasApplicationKey;
    }

    /**
     * Returns a safely masked version of the Backblaze B2 Key ID for diagnostic logging.
     * Never exposes the full Key ID or the Application Key.
     */
    public String getMaskedKeyId() {
        if (keyId == null || keyId.trim().isEmpty()) {
            return "NOT_SET";
        }
        String trimmed = keyId.trim();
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

    public String getEndpoint() {
        return endpoint;
    }

    public void setEndpoint(String endpoint) {
        this.endpoint = endpoint != null ? endpoint.trim() : "";
    }

    public String getRegion() {
        return region;
    }

    public void setRegion(String region) {
        this.region = region != null ? region.trim() : "";
    }

    public String getBucket() {
        return bucket;
    }

    public void setBucket(String bucket) {
        this.bucket = bucket != null ? bucket.trim() : "";
    }

    public String getKeyId() {
        return keyId;
    }

    public void setKeyId(String keyId) {
        this.keyId = keyId != null ? keyId.trim() : "";
    }

    public String getApplicationKey() {
        return applicationKey;
    }

    public void setApplicationKey(String applicationKey) {
        this.applicationKey = applicationKey != null ? applicationKey.trim() : "";
    }

    public long getMaxFileSizeBytes() {
        return maxFileSizeBytes;
    }

    public void setMaxFileSizeBytes(long maxFileSizeBytes) {
        this.maxFileSizeBytes = maxFileSizeBytes;
    }
}
