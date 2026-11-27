package com.careeriq.security.service;

/**
 * Service for delivering application emails such as password reset instructions.
 */
public interface EmailService {

    /**
     * Sends a password reset email containing a secure token link.
     *
     * @param toEmail       the recipient's email address
     * @param recipientName the recipient's display name
     * @param resetToken    the secure single-use reset token
     * @return true if successfully dispatched, false otherwise
     */
    boolean sendPasswordResetEmail(String toEmail, String recipientName, String resetToken);

    /**
     * Sends a one-time password (OTP) verification code for secure account recovery.
     *
     * @param toEmail           the recipient's email address
     * @param recipientName     the recipient's display name
     * @param otp               the one-time verification code
     * @param expirationMinutes validity window in minutes
     * @return true if successfully dispatched via SMTP, false otherwise
     */
    boolean sendPasswordResetOtp(String toEmail, String recipientName, String otp, int expirationMinutes);

    /**
     * Checks if the email service has a configured and available SMTP provider.
     *
     * @return true if SMTP mail sender is configured and ready to dispatch
     */
    boolean isConfigured();
}
