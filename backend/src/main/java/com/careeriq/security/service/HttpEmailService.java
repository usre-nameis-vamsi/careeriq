package com.careeriq.security.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Production-ready HTTPS REST API email delivery implementation operating over port 443.
 * Seamlessly delivers emails on platforms like Render Free where outbound SMTP ports (25, 465, 587)
 * are blocked by hosting firewalls.
 *
 * Supports free developer email APIs (Resend and Brevo) with zero credit card requirements,
 * verifies provider confirmation IDs before claiming delivery, and never leaks secrets or OTPs.
 */
@Service
@Primary
public class HttpEmailService implements EmailService {

    private static final Logger log = LoggerFactory.getLogger(HttpEmailService.class);
    private static final Pattern SENDER_PATTERN = Pattern.compile("^(?:\"?([^\"]*)\"?\\s*)?<([^>]+)>$");

    private final String apiKey;
    private final String provider;
    private final String fromEmail;
    private final String frontendUrl;
    private final String resendApiUrl;
    private final String brevoApiUrl;
    private final int timeoutSeconds;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private SmtpEmailService smtpFallback;

    @org.springframework.beans.factory.annotation.Autowired
    public HttpEmailService(
            @Value("${app.mail.api.key:}") String apiKey,
            @Value("${app.mail.api.provider:resend}") String provider,
            @Value("${app.mail.from:CareerIQ <onboarding@resend.dev>}") String fromEmail,
            @Value("${app.mail.frontend-url:http://localhost:4200}") String frontendUrl,
            @Value("${app.mail.api.resend-url:https://api.resend.com/emails}") String resendApiUrl,
            @Value("${app.mail.api.brevo-url:https://api.brevo.com/v3/smtp/email}") String brevoApiUrl,
            @Value("${app.mail.api.timeout-seconds:8}") int timeoutSeconds
    ) {
        this(
                apiKey,
                provider,
                fromEmail,
                frontendUrl,
                resendApiUrl,
                brevoApiUrl,
                timeoutSeconds,
                HttpClient.newBuilder()
                        .version(HttpClient.Version.HTTP_1_1)
                        .connectTimeout(Duration.ofSeconds(Math.max(3, timeoutSeconds / 2)))
                        .followRedirects(HttpClient.Redirect.NORMAL)
                        .build(),
                new ObjectMapper()
        );
    }

    public HttpEmailService(
            String apiKey,
            String provider,
            String fromEmail,
            String frontendUrl,
            String resendApiUrl,
            String brevoApiUrl,
            int timeoutSeconds,
            HttpClient httpClient,
            ObjectMapper objectMapper
    ) {
        this.apiKey = apiKey != null ? apiKey.trim() : "";
        this.provider = provider != null && !provider.isBlank() ? provider.trim().toLowerCase() : "resend";
        this.fromEmail = fromEmail != null && !fromEmail.isBlank() ? fromEmail.trim() : "CareerIQ <onboarding@resend.dev>";
        this.frontendUrl = frontendUrl != null && !frontendUrl.isBlank() ? frontendUrl.replaceAll("/+$", "") : "http://localhost:4200";
        this.resendApiUrl = resendApiUrl != null && !resendApiUrl.isBlank() ? resendApiUrl.trim() : "https://api.resend.com/emails";
        this.brevoApiUrl = brevoApiUrl != null && !brevoApiUrl.isBlank() ? brevoApiUrl.trim() : "https://api.brevo.com/v3/smtp/email";
        this.timeoutSeconds = timeoutSeconds > 0 ? timeoutSeconds : 8;
        this.httpClient = httpClient;
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
    }

    @Override
    public boolean isConfigured() {
        if (!apiKey.isBlank()) {
            return true;
        }
        return smtpFallback != null && smtpFallback.isConfigured();
    }

    public void setSmtpFallback(SmtpEmailService smtpFallback) {
        this.smtpFallback = smtpFallback;
    }

    public String resolveProvider() {
        if (apiKey.startsWith("re_")) {
            return "resend";
        }
        if (apiKey.startsWith("xkeysib-")) {
            return "brevo";
        }
        return provider;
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
            log.warn("[EMAIL_DELIVERY_UNCONFIGURED] Free email HTTPS API key is not configured (RESEND_API_KEY / BREVO_API_KEY is unset). Password reset email was not sent.");
            return false;
        }

        if (apiKey.isBlank() && smtpFallback != null && smtpFallback.isConfigured()) {
            log.info("[EMAIL_FALLBACK_SMTP] HTTPS API key not set; delegating password reset email to SMTP provider.");
            return smtpFallback.sendPasswordResetEmail(toEmail, recipientName, resetToken);
        }

        String subject = "CareerIQ — Password Reset Request";
        String textContent = "Hello " + safeName + ",\n\n" +
                "A request was received to reset the password for your CareerIQ account.\n\n" +
                "Please use the following secure link to reset your password:\n" +
                resetLink + "\n\n" +
                "This link will expire in 1 hour. If you did not initiate this request, you can safely ignore this email.\n\n" +
                "— The CareerIQ Team";

        String htmlContent = "<div style=\"font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;background-color:#0f172a;color:#f8fafc;padding:32px 24px;border-radius:12px;max-width:520px;margin:0 auto;\">" +
                "<h2 style=\"color:#818cf8;margin:0 0 12px 0;font-size:20px;\">CareerIQ Password Reset</h2>" +
                "<p style=\"font-size:15px;line-height:1.5;color:#cbd5e1;\">Hello " + escapeHtml(safeName) + ",</p>" +
                "<p style=\"font-size:15px;line-height:1.5;color:#cbd5e1;\">A request was received to reset the password for your CareerIQ account. Click the button below to choose a new password:</p>" +
                "<div style=\"text-align:center;margin:28px 0;\">" +
                "<a href=\"" + resetLink + "\" style=\"background-color:#6366f1;color:#ffffff;padding:12px 24px;border-radius:8px;font-weight:600;text-decoration:none;display:inline-block;\">Reset Password</a>" +
                "</div>" +
                "<p style=\"font-size:13px;color:#94a3b8;line-height:1.5;\">This link will expire in 1 hour. If you did not initiate this request, you can safely ignore this email.</p>" +
                "<hr style=\"border:none;border-top:1px solid #334155;margin:24px 0;\" />" +
                "<p style=\"font-size:12px;color:#64748b;margin:0;\">© 2026 CareerIQ Platform · Engineered for Tech Excellence</p>" +
                "</div>";

        return dispatchEmail(safeEmail, safeName, subject, textContent, htmlContent);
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
            log.warn("[EMAIL_DELIVERY_UNCONFIGURED] Free email HTTPS API key is not configured (RESEND_API_KEY / BREVO_API_KEY is unset). Password reset OTP was not dispatched.");
            return false;
        }

        if (apiKey.isBlank() && smtpFallback != null && smtpFallback.isConfigured()) {
            log.info("[EMAIL_FALLBACK_SMTP] HTTPS API key not set; delegating password reset OTP to SMTP provider.");
            return smtpFallback.sendPasswordResetOtp(toEmail, recipientName, otp, expirationMinutes);
        }

        String subject = "CareerIQ — Your Password Reset Verification Code";
        String textContent = "Hello " + safeName + ",\n\n" +
                "A request was received to reset the password for your CareerIQ account.\n\n" +
                "Your one-time verification code is:\n\n" +
                "    " + otp + "\n\n" +
                "This code will expire in " + expirationMinutes + " minutes.\n\n" +
                "If you did not initiate this request, you can safely ignore this email. Your account remains secure.\n\n" +
                "— The CareerIQ Team";

        String htmlContent = "<div style=\"font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;background-color:#0f172a;color:#f8fafc;padding:32px 24px;border-radius:12px;max-width:520px;margin:0 auto;\">" +
                "<div style=\"margin-bottom:20px;\">" +
                "<h2 style=\"color:#818cf8;margin:0 0 6px 0;font-size:20px;\">CareerIQ Account Recovery</h2>" +
                "<p style=\"color:#94a3b8;font-size:13px;margin:0;\">Precision Career Intelligence Platform</p>" +
                "</div>" +
                "<p style=\"font-size:15px;line-height:1.5;color:#cbd5e1;\">Hello " + escapeHtml(safeName) + ",</p>" +
                "<p style=\"font-size:15px;line-height:1.5;color:#cbd5e1;\">A request was received to reset the password for your CareerIQ account. Your single-use verification code is:</p>" +
                "<div style=\"background-color:#1e293b;border:1px solid #334155;border-radius:8px;padding:18px;text-align:center;margin:24px 0;\">" +
                "<span style=\"font-family:monospace;font-size:28px;font-weight:700;letter-spacing:6px;color:#38bdf8;\">" + otp + "</span>" +
                "</div>" +
                "<p style=\"font-size:13px;color:#94a3b8;line-height:1.5;\">This code will expire in " + expirationMinutes + " minutes. If you did not initiate this request, you can safely ignore this email; your account remains secure.</p>" +
                "<hr style=\"border:none;border-top:1px solid #334155;margin:24px 0;\" />" +
                "<p style=\"font-size:12px;color:#64748b;margin:0;\">© 2026 CareerIQ Platform · Engineered for Tech Excellence</p>" +
                "</div>";

        return dispatchEmail(safeEmail, safeName, subject, textContent, htmlContent);
    }

    private boolean dispatchEmail(String toEmail, String recipientName, String subject, String textContent, String htmlContent) {
        String activeProvider = resolveProvider();
        try {
            if ("brevo".equalsIgnoreCase(activeProvider)) {
                return sendViaBrevo(toEmail, recipientName, subject, textContent, htmlContent);
            } else {
                return sendViaResend(toEmail, subject, textContent, htmlContent);
            }
        } catch (HttpConnectTimeoutException e) {
            log.error("[EMAIL_HTTP_CONNECT_TIMEOUT] Failed to establish TLS handshake with {} HTTPS API on port 443: {}", activeProvider, e.getMessage());
            return false;
        } catch (HttpTimeoutException e) {
            log.error("[EMAIL_HTTP_TIMEOUT] Connection timed out while communicating with {} HTTPS API over port 443: {}", activeProvider, e.getMessage());
            return false;
        } catch (Exception e) {
            log.error("[EMAIL_DISPATCH_FAILED] Unexpected error transmitting email via {} HTTPS API: {}", activeProvider, e.getMessage());
            return false;
        }
    }

    private boolean sendViaResend(String toEmail, String subject, String textContent, String htmlContent) throws Exception {
        Map<String, Object> payload = Map.of(
                "from", fromEmail,
                "to", List.of(toEmail),
                "subject", subject,
                "text", textContent,
                "html", htmlContent
        );

        String json = objectMapper.writeValueAsString(payload);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(resendApiUrl))
                .timeout(Duration.ofSeconds(timeoutSeconds))
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        int statusCode = response.statusCode();
        String responseBody = response.body() != null ? response.body().trim() : "";

        if (statusCode >= 200 && statusCode < 300) {
            JsonNode root = objectMapper.readTree(responseBody);
            if (root != null && root.hasNonNull("id")) {
                String messageId = root.get("id").asText();
                log.info("[EMAIL_DELIVERY_SUCCESS] Email dispatched via Resend HTTPS API over port 443 (id={}) to {}", messageId, maskEmail(toEmail));
                return true;
            }
        }

        log.error("[EMAIL_PROVIDER_REJECTED] Resend HTTPS API rejected dispatch with HTTP status {}. Response: {}", statusCode, sanitizeResponse(responseBody));
        return false;
    }

    private boolean sendViaBrevo(String toEmail, String recipientName, String subject, String textContent, String htmlContent) throws Exception {
        Map<String, Object> sender = Map.of(
                "name", parseSenderName(fromEmail),
                "email", parseSenderEmail(fromEmail)
        );
        Map<String, Object> recipient = Map.of(
                "email", toEmail,
                "name", recipientName
        );

        Map<String, Object> payload = Map.of(
                "sender", sender,
                "to", List.of(recipient),
                "subject", subject,
                "textContent", textContent,
                "htmlContent", htmlContent
        );

        String json = objectMapper.writeValueAsString(payload);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(brevoApiUrl))
                .timeout(Duration.ofSeconds(timeoutSeconds))
                .header("api-key", apiKey)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        int statusCode = response.statusCode();
        String responseBody = response.body() != null ? response.body().trim() : "";

        if (statusCode >= 200 && statusCode < 300) {
            JsonNode root = objectMapper.readTree(responseBody);
            if (root != null && root.hasNonNull("messageId")) {
                String messageId = root.get("messageId").asText();
                log.info("[EMAIL_DELIVERY_SUCCESS] Email dispatched via Brevo HTTPS API over port 443 (messageId={}) to {}", messageId, maskEmail(toEmail));
                return true;
            }
        }

        log.error("[EMAIL_PROVIDER_REJECTED] Brevo HTTPS API rejected dispatch with HTTP status {}. Response: {}", statusCode, sanitizeResponse(responseBody));
        return false;
    }

    private String parseSenderName(String from) {
        if (from == null || from.isBlank()) return "CareerIQ";
        Matcher m = SENDER_PATTERN.matcher(from.trim());
        if (m.matches() && m.group(1) != null && !m.group(1).isBlank()) {
            return m.group(1).trim();
        }
        return "CareerIQ";
    }

    private String parseSenderEmail(String from) {
        if (from == null || from.isBlank()) return "noreply@careeriq.com";
        Matcher m = SENDER_PATTERN.matcher(from.trim());
        if (m.matches() && m.group(2) != null && !m.group(2).isBlank()) {
            return m.group(2).trim();
        }
        return from.trim();
    }

    private String sanitizeResponse(String body) {
        if (body == null || body.isBlank()) {
            return "[Empty response]";
        }
        if (body.length() > 300) {
            return body.substring(0, 300) + "...";
        }
        return body;
    }

    private String escapeHtml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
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
