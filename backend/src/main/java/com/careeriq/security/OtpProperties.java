package com.careeriq.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "app.auth.otp")
public class OtpProperties {

    private int expirationMinutes = 10;
    private int resendCooldownSeconds = 60;
    private int maxAttempts = 5;

    public int getExpirationMinutes() {
        return expirationMinutes > 0 ? expirationMinutes : 10;
    }

    public void setExpirationMinutes(int expirationMinutes) {
        this.expirationMinutes = expirationMinutes;
    }

    public int getResendCooldownSeconds() {
        return resendCooldownSeconds > 0 ? resendCooldownSeconds : 60;
    }

    public void setResendCooldownSeconds(int resendCooldownSeconds) {
        this.resendCooldownSeconds = resendCooldownSeconds;
    }

    public int getMaxAttempts() {
        return maxAttempts > 0 ? maxAttempts : 5;
    }

    public void setMaxAttempts(int maxAttempts) {
        this.maxAttempts = maxAttempts;
    }
}
