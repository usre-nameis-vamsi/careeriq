package com.careeriq.security.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SmtpEmailServiceTest {

    @Mock
    private JavaMailSender mailSender;

    @Mock
    private ObjectProvider<JavaMailSender> mailSenderProvider;

    @Test
    @DisplayName("Should successfully construct and send password reset email when mail sender is configured")
    void testSendPasswordResetEmailSuccess() {
        when(mailSenderProvider.getIfAvailable()).thenReturn(mailSender);

        SmtpEmailService service = new SmtpEmailService(
                mailSenderProvider,
                "noreply@careeriq.com",
                "https://careeriq.onrender.com"
        );

        service.sendPasswordResetEmail("user@example.com", "Jane Doe", "reset-token-123");

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());

        SimpleMailMessage msg = captor.getValue();
        assertEquals("noreply@careeriq.com", msg.getFrom());
        assertArrayEquals(new String[]{"user@example.com"}, msg.getTo());
        assertEquals("CareerIQ — Password Reset Request", msg.getSubject());
        assertNotNull(msg.getText());
        assertTrue(msg.getText().contains("https://careeriq.onrender.com/reset-password?token=reset-token-123"));
        assertTrue(msg.getText().contains("Jane Doe"));
    }

    @Test
    @DisplayName("Should gracefully handle missing mail sender without throwing exception")
    void testSendPasswordResetEmailWhenMailSenderNotConfigured() {
        when(mailSenderProvider.getIfAvailable()).thenReturn(null);

        SmtpEmailService service = new SmtpEmailService(
                mailSenderProvider,
                "noreply@careeriq.com",
                "http://localhost:4200"
        );

        assertDoesNotThrow(() ->
                service.sendPasswordResetEmail("user@example.com", "Jane Doe", "token-xyz")
        );
    }

    @Test
    @DisplayName("Should successfully construct and send password reset OTP when mail sender is configured")
    void testSendPasswordResetOtpSuccess() {
        when(mailSenderProvider.getIfAvailable()).thenReturn(mailSender);

        SmtpEmailService service = new SmtpEmailService(
                mailSenderProvider,
                "noreply@careeriq.com",
                "https://careeriq.onrender.com"
        );

        boolean result = service.sendPasswordResetOtp("user@example.com", "Jane Doe", "654321", 10);
        assertTrue(result);

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());

        SimpleMailMessage msg = captor.getValue();
        assertEquals("noreply@careeriq.com", msg.getFrom());
        assertArrayEquals(new String[]{"user@example.com"}, msg.getTo());
        assertEquals("CareerIQ — Your Password Reset Verification Code", msg.getSubject());
        assertNotNull(msg.getText());
        assertTrue(msg.getText().contains("654321"));
        assertTrue(msg.getText().contains("10 minutes"));
    }

    @Test
    @DisplayName("Should return false when mail sender is not configured for OTP")
    void testSendPasswordResetOtpUnconfigured() {
        when(mailSenderProvider.getIfAvailable()).thenReturn(null);

        SmtpEmailService service = new SmtpEmailService(
                mailSenderProvider,
                "noreply@careeriq.com",
                "http://localhost:4200"
        );

        assertFalse(service.isConfigured());
        boolean result = service.sendPasswordResetOtp("user@example.com", "Jane Doe", "654321", 10);
        assertFalse(result);
    }

    @Test
    @DisplayName("Should gracefully catch MailAuthenticationException and return false")
    void testSendPasswordResetOtpAuthFailure() {
        when(mailSenderProvider.getIfAvailable()).thenReturn(mailSender);
        doThrow(new org.springframework.mail.MailAuthenticationException("Bad credentials"))
                .when(mailSender).send(any(SimpleMailMessage.class));

        SmtpEmailService service = new SmtpEmailService(
                mailSenderProvider,
                "noreply@careeriq.com",
                "http://localhost:4200"
        );

        boolean result = service.sendPasswordResetOtp("user@example.com", "Jane Doe", "654321", 10);
        assertFalse(result);
    }

    @Test
    @DisplayName("Should ignore dispatch when recipient email or token is null or blank")
    void testSendPasswordResetEmailInvalidInput() {
        SmtpEmailService service = new SmtpEmailService(
                mailSenderProvider,
                "noreply@careeriq.com",
                "http://localhost:4200"
        );

        service.sendPasswordResetEmail("", "Jane", "token");
        service.sendPasswordResetEmail("user@example.com", "Jane", "   ");

        verifyNoInteractions(mailSenderProvider);
    }
}
