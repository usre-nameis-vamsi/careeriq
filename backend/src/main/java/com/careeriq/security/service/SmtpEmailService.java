package com.careeriq.security.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * Production-ready SMTP email delivery implementation.
 * Seamlessly delivers emails when JavaMailSender is configured with SMTP host credentials,
 * or safely logs simulated dispatch when running in offline or test environments.
 */
@Service
public class SmtpEmailService implements EmailService {

    private static final Logger log = LoggerFactory.getLogger(SmtpEmailService.class);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final String fromEmail;
    private final String frontendUrl;

    public SmtpEmailService(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            @Value("${app.mail.from:noreply@careeriq.com}") String fromEmail,
            @Value("${app.mail.frontend-url:http://localhost:4200}") String frontendUrl
    ) {
        this.mailSenderProvider = mailSenderProvider;
        this.fromEmail = fromEmail != null && !fromEmail.isBlank() ? fromEmail.trim() : "noreply@careeriq.com";
        this.frontendUrl = frontendUrl != null && !frontendUrl.isBlank() ? frontendUrl.replaceAll("/+$", "") : "http://localhost:4200";
    }

    @Override
    public void sendPasswordResetEmail(String toEmail, String recipientName, String resetToken) {
        if (toEmail == null || toEmail.isBlank() || resetToken == null || resetToken.isBlank()) {
            log.warn("Cannot send password reset email: missing recipient email or reset token");
            return;
        }

        String safeEmail = toEmail.trim();
        String safeName = (recipientName != null && !recipientName.isBlank()) ? recipientName.trim() : "CareerIQ User";
        String resetLink = frontendUrl + "/reset-password?token=" + resetToken;

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();

        if (mailSender != null) {
            try {
                SimpleMailMessage message = new SimpleMailMessage();
                message.setFrom(fromEmail);
                message.setTo(safeEmail);
                message.setSubject("CareerIQ — Password Reset Request");
                message.setText(
                        "Hello " + safeName + ",\n\n" +
                        "A request was received to reset the password for your CareerIQ account.\n\n" +
                        "Please use the following secure link to reset your password:\n" +
                        resetLink + "\n\n" +
                        "This link will expire in 1 hour. If you did not initiate this request, you can safely ignore this email.\n\n" +
                        "— The CareerIQ Team"
                );
                mailSender.send(message);
                log.info("Secure password reset email dispatched to {}", safeEmail);
            } catch (Exception e) {
                log.error("Failed to dispatch password reset email to {}: {}", safeEmail, e.getMessage());
            }
        } else {
            log.info("Password reset requested for {}. SMTP server not configured; simulated email dispatch complete.", safeEmail);
        }
    }
}
