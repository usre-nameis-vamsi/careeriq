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
     */
    void sendPasswordResetEmail(String toEmail, String recipientName, String resetToken);
}
