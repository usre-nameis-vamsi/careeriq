package com.careeriq.security.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Service;

/**
 * Legacy SMTP email delivery implementation.
 * Note: Render Free blocks outbound SMTP ports (25, 465, 587).
 * Replaced in production by HttpEmailService operating over HTTPS port 443.
 * Preserved as an optional local fallback when SPRING_MAIL_HOST is configured.
 */
@Deprecated
@org.springframework.stereotype.Component
public class SmtpEmailService implements EmailService {

    private static final Logger log = LoggerFactory.getLogger(SmtpEmailService.class);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final String fromEmail;
    private final String frontendUrl;

    @org.springframework.beans.factory.annotation.Autowired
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
    public boolean isConfigured() {
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            return false;
        }
        if (mailSender instanceof JavaMailSenderImpl impl) {
            String host = impl.getHost();
            return host != null && !host.isBlank();
        }
        return true;
    }

    @Override
    public boolean sendPasswordResetEmail(String toEmail, String recipientName, String resetToken) {
        if (toEmail == null || toEmail.isBlank() || resetToken == null || resetToken.isBlank()) {
            log.warn("[EMAIL_VALIDATION_ERROR] Cannot send password reset email: missing recipient email or reset token");
            return false;
        }

        String safeEmail = toEmail.trim();
        String safeName = (recipientName != null && !recipientName.isBlank()) ? recipientName.trim() : "CareerIQ User";
        String resetLink = frontendUrl + "/reset-password?token=" + resetToken;

        if (!isConfigured()) {
            log.warn("[EMAIL_DELIVERY_UNCONFIGURED] SMTP provider not configured on server (SPRING_MAIL_HOST is unset). Password reset email was not sent.");
            return false;
        }

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            log.warn("[EMAIL_DELIVERY_UNCONFIGURED] JavaMailSender bean is unavailable.");
            return false;
        }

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
            log.info("[EMAIL_DELIVERY_SUCCESS] Secure password reset email dispatched to {}", maskEmail(safeEmail));
            return true;
        } catch (MailAuthenticationException e) {
            log.error("[SMTP_AUTH_ERROR] Authentication failed against SMTP server. Verify SPRING_MAIL_USERNAME and SPRING_MAIL_PASSWORD credentials in Render dashboard. Details: {}", e.getMessage());
            return false;
        } catch (MailSendException e) {
            log.error("[SMTP_SEND_ERROR] Delivery failure during SMTP transmission to {}: {}", maskEmail(safeEmail), e.getMessage());
            return false;
        } catch (Exception e) {
            log.error("[SMTP_DELIVERY_FAILED] Unexpected error dispatching password reset email to {}: {}", maskEmail(safeEmail), e.getMessage());
            return false;
        }
    }

    @Override
    public boolean sendPasswordResetOtp(String toEmail, String recipientName, String otp, int expirationMinutes) {
        if (toEmail == null || toEmail.isBlank() || otp == null || otp.isBlank()) {
            log.warn("[EMAIL_VALIDATION_ERROR] Cannot send password reset OTP: missing recipient email or OTP");
            return false;
        }

        String safeEmail = toEmail.trim();
        String safeName = (recipientName != null && !recipientName.isBlank()) ? recipientName.trim() : "CareerIQ User";

        if (!isConfigured()) {
            log.warn("[EMAIL_DELIVERY_UNCONFIGURED] SMTP provider not configured on server (SPRING_MAIL_HOST is unset). Password reset OTP was not dispatched.");
            return false;
        }

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            log.warn("[EMAIL_DELIVERY_UNCONFIGURED] JavaMailSender bean is unavailable.");
            return false;
        }

        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromEmail);
            message.setTo(safeEmail);
            message.setSubject("CareerIQ — Your Password Reset Verification Code");
            message.setText(
                    "Hello " + safeName + ",\n\n" +
                    "A request was received to reset the password for your CareerIQ account.\n\n" +
                    "Your one-time verification code is:\n\n" +
                    "    " + otp + "\n\n" +
                    "This code will expire in " + expirationMinutes + " minutes.\n\n" +
                    "If you did not initiate this request, you can safely ignore this email. Your account remains secure.\n\n" +
                    "— The CareerIQ Team"
            );
            mailSender.send(message);
            log.info("[EMAIL_DELIVERY_SUCCESS] Secure password reset OTP email dispatched successfully to {}", maskEmail(safeEmail));
            return true;
        } catch (MailAuthenticationException e) {
            log.error("[SMTP_AUTH_ERROR] Authentication failed against SMTP server. Verify SPRING_MAIL_USERNAME and SPRING_MAIL_PASSWORD credentials in Render dashboard. Details: {}", e.getMessage());
            return false;
        } catch (MailSendException e) {
            log.error("[SMTP_SEND_ERROR] Delivery failure during SMTP transmission to {}: {}", maskEmail(safeEmail), e.getMessage());
            return false;
        } catch (Exception e) {
            log.error("[SMTP_DELIVERY_FAILED] Unexpected error dispatching password reset OTP email to {}: {}", maskEmail(safeEmail), e.getMessage());
            return false;
        }
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return "***";
        }
        String[] parts = email.split("@", 2);
        String name = parts[0];
        String domain = parts[1];
        if (name.length() <= 2) {
            return name.charAt(0) + "***@" + domain;
        }
        return name.charAt(0) + "***" + name.charAt(name.length() - 1) + "@" + domain;
    }
}
