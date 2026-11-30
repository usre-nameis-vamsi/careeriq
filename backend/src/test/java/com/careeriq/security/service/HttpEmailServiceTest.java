package com.careeriq.security.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HttpEmailServiceTest {

    @Mock
    private HttpClient httpClient;

    @Mock
    private HttpResponse<String> httpResponse;

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
    }

    @Test
    @DisplayName("Should successfully dispatch OTP via Resend HTTPS API over port 443 when provider confirms with ID")
    void testSendPasswordResetOtpResendSuccess() throws Exception {
        when(httpResponse.statusCode()).thenReturn(200);
        when(httpResponse.body()).thenReturn("{\"id\":\"msg_resend_123456\"}");
        doReturn(httpResponse).when(httpClient).send(any(HttpRequest.class), any());

        HttpEmailService service = new HttpEmailService(
                "re_test_api_key_123",
                "resend",
                "CareerIQ <onboarding@resend.dev>",
                "https://careeriq.onrender.com",
                "https://api.resend.com/emails",
                "https://api.brevo.com/v3/smtp/email",
                8,
                httpClient,
                objectMapper
        );

        assertTrue(service.isConfigured());
        assertEquals("resend", service.resolveProvider());

        boolean result = service.sendPasswordResetOtp("candidate@example.com", "Alex Morgan", "849201", 10);
        assertTrue(result);

        ArgumentCaptor<HttpRequest> captor = ArgumentCaptor.forClass(HttpRequest.class);
        verify(httpClient).send(captor.capture(), any());

        HttpRequest request = captor.getValue();
        assertEquals("https://api.resend.com/emails", request.uri().toString());
        assertEquals("POST", request.method());
        assertTrue(request.headers().firstValue("Authorization").orElse("").contains("re_test_api_key_123"));
        assertEquals("application/json", request.headers().firstValue("Content-Type").orElse(""));
    }

    @Test
    @DisplayName("Should successfully dispatch OTP via Brevo HTTPS API over port 443 when provider confirms with messageId")
    void testSendPasswordResetOtpBrevoSuccess() throws Exception {
        when(httpResponse.statusCode()).thenReturn(201);
        when(httpResponse.body()).thenReturn("{\"messageId\":\"<brevo_msg_98765@smtp-relay.brevo.com>\"}");
        doReturn(httpResponse).when(httpClient).send(any(HttpRequest.class), any());

        HttpEmailService service = new HttpEmailService(
                "xkeysib-test_brevo_key_456",
                "brevo",
                "CareerIQ <notifications@careeriq.com>",
                "https://careeriq.onrender.com",
                "https://api.resend.com/emails",
                "https://api.brevo.com/v3/smtp/email",
                8,
                httpClient,
                objectMapper
        );

        assertTrue(service.isConfigured());
        assertEquals("brevo", service.resolveProvider());

        boolean result = service.sendPasswordResetOtp("candidate@example.com", "Alex Morgan", "849201", 10);
        assertTrue(result);

        ArgumentCaptor<HttpRequest> captor = ArgumentCaptor.forClass(HttpRequest.class);
        verify(httpClient).send(captor.capture(), any());

        HttpRequest request = captor.getValue();
        assertEquals("https://api.brevo.com/v3/smtp/email", request.uri().toString());
        assertEquals("POST", request.method());
        assertEquals("xkeysib-test_brevo_key_456", request.headers().firstValue("api-key").orElse(""));
    }

    @Test
    @DisplayName("Should return false when email API key is not configured")
    void testSendPasswordResetOtpUnconfigured() {
        HttpEmailService service = new HttpEmailService(
                "",
                "resend",
                "CareerIQ <onboarding@resend.dev>",
                "https://careeriq.onrender.com",
                "https://api.resend.com/emails",
                "https://api.brevo.com/v3/smtp/email",
                8,
                httpClient,
                objectMapper
        );

        assertFalse(service.isConfigured());
        boolean result = service.sendPasswordResetOtp("candidate@example.com", "Alex Morgan", "849201", 10);
        assertFalse(result);
        verifyNoInteractions(httpClient);
    }

    @Test
    @DisplayName("Should return false and not claim success when provider rejects request (e.g. HTTP 422 unverified domain)")
    void testSendPasswordResetOtpProviderRejection() throws Exception {
        when(httpResponse.statusCode()).thenReturn(422);
        when(httpResponse.body()).thenReturn("{\"statusCode\":422,\"message\":\"The from address does not match verified domain\",\"name\":\"validation_error\"}");
        doReturn(httpResponse).when(httpClient).send(any(HttpRequest.class), any());

        HttpEmailService service = new HttpEmailService(
                "re_test_key",
                "resend",
                "CareerIQ <custom@unverified.com>",
                "https://careeriq.onrender.com",
                "https://api.resend.com/emails",
                "https://api.brevo.com/v3/smtp/email",
                8,
                httpClient,
                objectMapper
        );

        boolean result = service.sendPasswordResetOtp("candidate@example.com", "Alex Morgan", "849201", 10);
        assertFalse(result, "Service must NEVER claim email was sent when provider rejects with HTTP 4xx");
    }

    @Test
    @DisplayName("Should return false gracefully when HTTPS connection times out")
    void testSendPasswordResetOtpHttptimeout() throws Exception {
        when(httpClient.send(any(HttpRequest.class), any())).thenThrow(new HttpTimeoutException("Connection timed out"));

        HttpEmailService service = new HttpEmailService(
                "re_test_key",
                "resend",
                "CareerIQ <onboarding@resend.dev>",
                "https://careeriq.onrender.com",
                "https://api.resend.com/emails",
                "https://api.brevo.com/v3/smtp/email",
                8,
                httpClient,
                objectMapper
        );

        boolean result = service.sendPasswordResetOtp("candidate@example.com", "Alex Morgan", "849201", 10);
        assertFalse(result);
    }

    @Test
    @DisplayName("Should successfully dispatch token-based password reset email via HTTPS API")
    void testSendPasswordResetEmailSuccess() throws Exception {
        when(httpResponse.statusCode()).thenReturn(200);
        when(httpResponse.body()).thenReturn("{\"id\":\"email_reset_msg_888\"}");
        doReturn(httpResponse).when(httpClient).send(any(HttpRequest.class), any());

        HttpEmailService service = new HttpEmailService(
                "re_test_key",
                "resend",
                "CareerIQ <onboarding@resend.dev>",
                "https://careeriq-frontend-a984.onrender.com",
                "https://api.resend.com/emails",
                "https://api.brevo.com/v3/smtp/email",
                8,
                httpClient,
                objectMapper
        );

        boolean result = service.sendPasswordResetEmail("user@example.com", "Sam Smith", "secure-token-999");
        assertTrue(result);

        ArgumentCaptor<HttpRequest> captor = ArgumentCaptor.forClass(HttpRequest.class);
        verify(httpClient).send(captor.capture(), any());

        HttpRequest request = captor.getValue();
        assertEquals("https://api.resend.com/emails", request.uri().toString());
    }

    @Test
    @DisplayName("Should reject invalid inputs with false without calling provider")
    void testInvalidInputs() {
        HttpEmailService service = new HttpEmailService(
                "re_test_key",
                "resend",
                "CareerIQ <onboarding@resend.dev>",
                "https://careeriq.onrender.com",
                "https://api.resend.com/emails",
                "https://api.brevo.com/v3/smtp/email",
                8,
                httpClient,
                objectMapper
        );

        assertFalse(service.sendPasswordResetOtp("", "Alex", "123456", 10));
        assertFalse(service.sendPasswordResetOtp(null, "Alex", "123456", 10));
        assertFalse(service.sendPasswordResetOtp("alex@test.com", "Alex", "", 10));
        assertFalse(service.sendPasswordResetOtp("alex@test.com", "Alex", null, 10));
        assertFalse(service.sendPasswordResetEmail("", "Alex", "token"));
        assertFalse(service.sendPasswordResetEmail("alex@test.com", "Alex", ""));

        verifyNoInteractions(httpClient);
    }

    @Test
    @DisplayName("Should delegate to SMTP fallback when HTTPS API key is missing and SMTP is configured")
    void testFallbackToSmtpWhenApiKeyMissing() {
        SmtpEmailService mockSmtp = mock(SmtpEmailService.class);
        when(mockSmtp.isConfigured()).thenReturn(true);
        when(mockSmtp.sendPasswordResetOtp(anyString(), anyString(), anyString(), anyInt())).thenReturn(true);
        when(mockSmtp.sendPasswordResetEmail(anyString(), anyString(), anyString())).thenReturn(true);

        HttpEmailService service = new HttpEmailService(
                "",
                "resend",
                "CareerIQ <onboarding@resend.dev>",
                "https://careeriq.onrender.com",
                "https://api.resend.com/emails",
                "https://api.brevo.com/v3/smtp/email",
                8,
                httpClient,
                objectMapper
        );
        service.setSmtpFallback(mockSmtp);

        assertTrue(service.isConfigured());
        assertTrue(service.sendPasswordResetOtp("user@test.com", "User", "123456", 10));
        assertTrue(service.sendPasswordResetEmail("user@test.com", "User", "tok-123"));

        verify(mockSmtp).sendPasswordResetOtp("user@test.com", "User", "123456", 10);
        verify(mockSmtp).sendPasswordResetEmail("user@test.com", "User", "tok-123");
        verifyNoInteractions(httpClient);
    }

    @Test
    @DisplayName("Should use HTTPS API and ignore SMTP fallback when HTTPS API key is configured")
    void testPreferHttpsApiOverSmtp() throws Exception {
        when(httpResponse.statusCode()).thenReturn(200);
        when(httpResponse.body()).thenReturn("{\"id\":\"msg_https_443\"}");
        doReturn(httpResponse).when(httpClient).send(any(HttpRequest.class), any());

        SmtpEmailService mockSmtp = mock(SmtpEmailService.class);

        HttpEmailService service = new HttpEmailService(
                "re_valid_key",
                "resend",
                "CareerIQ <onboarding@resend.dev>",
                "https://careeriq.onrender.com",
                "https://api.resend.com/emails",
                "https://api.brevo.com/v3/smtp/email",
                8,
                httpClient,
                objectMapper
        );
        service.setSmtpFallback(mockSmtp);

        assertTrue(service.isConfigured());
        assertTrue(service.sendPasswordResetOtp("user@test.com", "User", "123456", 10));

        verifyNoInteractions(mockSmtp);
        verify(httpClient).send(any(HttpRequest.class), any());
    }
}
