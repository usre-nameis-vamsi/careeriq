package com.careeriq.resume.storage.b2;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Phase 5.4.4: Backblaze B2 Properties Configuration Tests")
class B2PropertiesTest {

    @Test
    @DisplayName("Should have correct default production endpoint, region, and bucket")
    void testDefaults() {
        B2Properties properties = new B2Properties();
        assertEquals("https://s3.us-east-005.backblazeb2.com", properties.getEndpoint());
        assertEquals("us-east-005", properties.getRegion());
        assertEquals("careeriq-private-storage-2026", properties.getBucket());
        assertTrue(properties.isEnabled());
        assertEquals(5242880L, properties.getMaxFileSizeBytes());
        assertFalse(properties.isConfigured(), "Should not be configured without keyId and applicationKey");
    }

    @Test
    @DisplayName("Should report isConfigured true when all credentials and parameters are non-blank")
    void testIsConfiguredTrue() {
        B2Properties properties = new B2Properties();
        properties.setKeyId("005a1b2c3d4e5f60000000001");
        properties.setApplicationKey("K005abc123def456ghi789jkl012345");

        assertTrue(properties.isConfigured());
    }

    @Test
    @DisplayName("Should report isConfigured false when any required parameter is blank or missing")
    void testIsConfiguredFalseWhenMissingParams() {
        B2Properties properties = new B2Properties();
        properties.setKeyId("test-key-id");
        properties.setApplicationKey("");
        assertFalse(properties.isConfigured());

        properties.setApplicationKey("test-app-key");
        properties.setBucket("");
        assertFalse(properties.isConfigured());

        properties.setBucket("careeriq-private-storage-2026");
        properties.setEndpoint("");
        assertFalse(properties.isConfigured());

        properties.setEndpoint("https://s3.us-east-005.backblazeb2.com");
        properties.setRegion("");
        assertFalse(properties.isConfigured());

        properties.setRegion("us-east-005");
        properties.setEnabled(false);
        assertFalse(properties.isConfigured());
    }

    @Test
    @DisplayName("Should mask Key ID safely and never expose Application Key")
    void testMaskedKeyId() {
        B2Properties properties = new B2Properties();
        assertEquals("NOT_SET", properties.getMaskedKeyId());

        properties.setKeyId("short");
        assertEquals("******", properties.getMaskedKeyId());

        properties.setKeyId("005a1b2c3d4e5f60000000001");
        String masked = properties.getMaskedKeyId();
        assertTrue(masked.startsWith("005a..."));
        assertTrue(masked.endsWith("01"));
        assertFalse(masked.contains("1b2c3d4e5f6"));

        properties.setApplicationKey("SUPER_SECRET_KEY_NEVER_LOGGED");
        assertFalse(properties.getMaskedKeyId().contains("SUPER_SECRET"));
    }

    @Test
    @DisplayName("Should support configurable max file size limit")
    void testConfigurableMaxFileSize() {
        B2Properties properties = new B2Properties();
        properties.setMaxFileSizeBytes(10485760L); // 10MB
        assertEquals(10485760L, properties.getMaxFileSizeBytes());
    }
}
