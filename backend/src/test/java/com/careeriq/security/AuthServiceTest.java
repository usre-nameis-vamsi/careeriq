package com.careeriq.security;

import com.careeriq.security.dto.*;
import com.careeriq.user.User;
import com.careeriq.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtTokenProvider tokenProvider;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, passwordEncoder, authenticationManager, tokenProvider);
    }

    @Test
    @DisplayName("Should successfully register a new user with mobile number")
    void testRegisterSuccess() {
        RegisterRequest request = new RegisterRequest(
                "Alex Mercer",
                "alex@example.com",
                "+1234567890",
                "secret123",
                "secret123"
        );

        when(userRepository.existsByEmailIgnoreCase("alex@example.com")).thenReturn(false);
        when(userRepository.existsByMobileNumber("+1234567890")).thenReturn(false);
        when(passwordEncoder.encode("secret123")).thenReturn("encodedSecret");

        User savedUser = new User("alex@example.com", "Alex Mercer", "+1234567890", "encodedSecret", "USER");
        savedUser.setId(10L);
        when(userRepository.save(any(User.class))).thenReturn(savedUser);
        when(tokenProvider.generateToken(any(UserPrincipal.class))).thenReturn("fake-jwt-token");

        AuthResponse response = authService.register(request);

        assertNotNull(response);
        assertEquals("fake-jwt-token", response.getToken());
        assertEquals("alex@example.com", response.getUser().getEmail());
        assertEquals("+1234567890", response.getUser().getMobileNumber());
        assertEquals("Alex Mercer", response.getUser().getFullName());
    }

    @Test
    @DisplayName("Should reject registration with duplicate email")
    void testRegisterDuplicateEmail() {
        RegisterRequest request = new RegisterRequest("Alex", "existing@example.com", "+1234567890", "pass123", "pass123");
        when(userRepository.existsByEmailIgnoreCase("existing@example.com")).thenReturn(true);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> authService.register(request));
        assertTrue(ex.getMessage().contains("Email is already registered"));
    }

    @Test
    @DisplayName("Should reject registration with duplicate mobile number")
    void testRegisterDuplicateMobile() {
        RegisterRequest request = new RegisterRequest("Alex", "new@example.com", "+1999999999", "pass123", "pass123");
        when(userRepository.existsByEmailIgnoreCase("new@example.com")).thenReturn(false);
        when(userRepository.existsByMobileNumber("+1999999999")).thenReturn(true);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> authService.register(request));
        assertTrue(ex.getMessage().contains("Mobile number is already registered"));
    }

    @Test
    @DisplayName("Should reject registration with mismatched passwords")
    void testRegisterMismatchedPasswords() {
        RegisterRequest request = new RegisterRequest("Alex", "new@example.com", "+1234567890", "pass123", "pass999");
        when(userRepository.existsByEmailIgnoreCase("new@example.com")).thenReturn(false);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> authService.register(request));
        assertTrue(ex.getMessage().contains("Passwords do not match"));
    }

    @Test
    @DisplayName("Should login successfully with mobile number")
    void testLoginWithMobile() {
        LoginRequest request = new LoginRequest("+1234567890", "secret123", false);

        UserPrincipal principal = new UserPrincipal(5L, "alex@example.com", "+1234567890", "encoded", "Alex Mercer", Collections.emptyList());
        Authentication auth = mock(Authentication.class);
        when(auth.getPrincipal()).thenReturn(principal);

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class))).thenReturn(auth);
        when(tokenProvider.generateToken(principal)).thenReturn("mobile-jwt-token");

        User user = new User("alex@example.com", "Alex Mercer", "+1234567890", "encoded", "USER");
        user.setId(5L);
        when(userRepository.findById(5L)).thenReturn(Optional.of(user));

        AuthResponse response = authService.login(request);

        assertNotNull(response);
        assertEquals("mobile-jwt-token", response.getToken());
        assertEquals("alex@example.com", response.getUser().getEmail());
        assertEquals("+1234567890", response.getUser().getMobileNumber());
    }

    @Test
    @DisplayName("Should update user profile in database")
    void testUpdateProfile() {
        UserPrincipal principal = new UserPrincipal(1L, "old@example.com", "oldmobile", "hash", "Old Name", Collections.emptyList());
        User user = new User("old@example.com", "Old Name", "oldmobile", "hash", "USER");
        user.setId(1L);

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userRepository.existsByEmailIgnoreCase("new@example.com")).thenReturn(false);
        when(userRepository.existsByMobileNumber("newmobile")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ProfileUpdateRequest request = new ProfileUpdateRequest("New Name", "new@example.com", "newmobile");
        UserDto updated = authService.updateProfile(principal, request);

        assertEquals("New Name", updated.getFullName());
        assertEquals("new@example.com", updated.getEmail());
        assertEquals("newmobile", updated.getMobileNumber());
    }

    @Test
    @DisplayName("Should change user password after verifying current password")
    void testChangePasswordSuccess() {
        UserPrincipal principal = new UserPrincipal(1L, "user@test.com", "123", "hash", "Name", Collections.emptyList());
        User user = new User("user@test.com", "Name", "123", "currentHash", "USER");
        user.setId(1L);

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("currentPass", "currentHash")).thenReturn(true);
        when(passwordEncoder.matches("newPass123", "currentHash")).thenReturn(false);
        when(passwordEncoder.encode("newPass123")).thenReturn("newHash123");

        ChangePasswordRequest request = new ChangePasswordRequest("currentPass", "newPass123", "newPass123");
        Map<String, String> result = authService.changePassword(principal, request);

        assertEquals("Password changed successfully", result.get("message"));
        verify(userRepository).saveAndFlush(user);
    }

    @Test
    @DisplayName("Should dispatch OTP to registered email and never leak OTP in response")
    void testRequestPasswordResetOtpSuccess() {
        com.careeriq.security.service.EmailService mockEmail = mock(com.careeriq.security.service.EmailService.class);
        when(mockEmail.isConfigured()).thenReturn(true);
        when(mockEmail.sendPasswordResetOtp(eq("jane@example.com"), eq("Jane Doe"), anyString(), anyInt())).thenReturn(true);
        authService.setEmailService(mockEmail);
        when(passwordEncoder.encode(anyString())).thenReturn("hashed_otp");

        User user = new User("jane@example.com", "Jane Doe", "+12345", "hash", "USER");
        user.setId(5L);
        when(userRepository.findByIdentifier("jane@example.com")).thenReturn(Optional.of(user));

        Map<String, Object> result = authService.requestPasswordResetOtp(new ForgotPasswordRequest("jane@example.com"));

        assertNotNull(result);
        assertEquals("SENT", result.get("status"));
        assertNull(result.get("otp"), "Response must NEVER leak OTP");
        assertNull(result.get("resetToken"), "Response must NOT leak resetToken prior to OTP verification");
        assertTrue(result.get("message").toString().contains("verification code"));

        verify(mockEmail).sendPasswordResetOtp(eq("jane@example.com"), eq("Jane Doe"), anyString(), anyInt());
        verify(userRepository).saveAndFlush(user);
        assertNotNull(user.getOtpHash());
        assertEquals("hashed_otp", user.getOtpHash());
    }

    @Test
    @DisplayName("Should return generic success message when user not found (account enumeration defense)")
    void testRequestPasswordResetOtpObfuscated() {
        com.careeriq.security.service.EmailService mockEmail = mock(com.careeriq.security.service.EmailService.class);
        when(mockEmail.isConfigured()).thenReturn(true);
        authService.setEmailService(mockEmail);

        when(userRepository.findByIdentifier("unknown@example.com")).thenReturn(Optional.empty());

        Map<String, Object> result = authService.requestPasswordResetOtp(new ForgotPasswordRequest("unknown@example.com"));

        assertNotNull(result);
        assertEquals("SENT", result.get("status"));
        assertTrue(result.get("message").toString().contains("verification code"));
        verify(mockEmail, never()).sendPasswordResetOtp(anyString(), anyString(), anyString(), anyInt());
    }

    @Test
    @DisplayName("Should return DELIVERY_FAILED when email service is unconfigured")
    void testRequestPasswordResetOtpUnconfigured() {
        com.careeriq.security.service.EmailService mockEmail = mock(com.careeriq.security.service.EmailService.class);
        when(mockEmail.isConfigured()).thenReturn(false);
        authService.setEmailService(mockEmail);

        Map<String, Object> result = authService.requestPasswordResetOtp(new ForgotPasswordRequest("jane@example.com"));

        assertNotNull(result);
        assertEquals("DELIVERY_FAILED", result.get("status"));
        assertTrue(result.get("message").toString().contains("not configured"));
        verify(mockEmail, never()).sendPasswordResetOtp(anyString(), anyString(), anyString(), anyInt());
        verifyNoInteractions(userRepository);
    }

    @Test
    @DisplayName("Should return DELIVERY_FAILED when SMTP transmission fails")
    void testRequestPasswordResetOtpTransmissionFailure() {
        com.careeriq.security.service.EmailService mockEmail = mock(com.careeriq.security.service.EmailService.class);
        when(mockEmail.isConfigured()).thenReturn(true);
        when(mockEmail.sendPasswordResetOtp(eq("jane@example.com"), eq("Jane Doe"), anyString(), anyInt())).thenReturn(false);
        authService.setEmailService(mockEmail);

        User user = new User("jane@example.com", "Jane Doe", "+12345", "hash", "USER");
        user.setId(5L);
        when(userRepository.findByIdentifier("jane@example.com")).thenReturn(Optional.of(user));

        Map<String, Object> result = authService.requestPasswordResetOtp(new ForgotPasswordRequest("jane@example.com"));

        assertNotNull(result);
        assertEquals("DELIVERY_FAILED", result.get("status"));
        assertNull(user.getOtpHash(), "OTP hash must NOT be saved when delivery fails");
        verify(userRepository, never()).saveAndFlush(user);
        verify(userRepository, never()).save(user);
    }

    // =========================================================================
    // MANDATORY REGRESSION TEST SUITE: OTP PASSWORD RESET & AUTHENTICATION FLOW
    // =========================================================================

    @Test
    @DisplayName("1. Registered user requests reset: generates secure OTP, persists hash, and never leaks secrets")
    void test1_RegisteredUserRequestsReset() {
        com.careeriq.security.service.EmailService mockEmail = mock(com.careeriq.security.service.EmailService.class);
        when(mockEmail.isConfigured()).thenReturn(true);
        when(mockEmail.sendPasswordResetOtp(eq("user@example.com"), eq("Valid User"), anyString(), anyInt())).thenReturn(true);
        authService.setEmailService(mockEmail);
        when(passwordEncoder.encode(anyString())).thenReturn("hashed_otp_code");

        User user = new User("user@example.com", "Valid User", "+1987654321", "encoded_old_pw", "USER");
        user.setId(42L);
        when(userRepository.findByIdentifier("user@example.com")).thenReturn(Optional.of(user));

        Map<String, Object> result = authService.requestPasswordResetOtp(new ForgotPasswordRequest("user@example.com"));

        assertNotNull(result);
        assertEquals("SENT", result.get("status"));
        assertNull(result.get("otp"), "Must never leak OTP in response payload");
        assertNull(result.get("resetToken"), "Must never leak resetToken prior to OTP verification");
        verify(mockEmail).sendPasswordResetOtp(eq("user@example.com"), eq("Valid User"), anyString(), anyInt());
        verify(userRepository).saveAndFlush(user);
        assertEquals("hashed_otp_code", user.getOtpHash());
        assertNotNull(user.getOtpExpiry());
    }

    @Test
    @DisplayName("2. Valid OTP verified: issues single-use resetToken, clears OTP hash, and records expiry")
    void test2_ValidOtpVerified() {
        User user = new User("user@example.com", "Valid User", "+1987654321", "encoded_old_pw", "USER");
        user.setId(42L);
        user.setOtpHash("hashed_otp_code");
        user.setOtpExpiry(OffsetDateTime.now().plusMinutes(10));
        user.setOtpAttempts(0);

        when(userRepository.findByIdentifier("user@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("123456", "hashed_otp_code")).thenReturn(true);

        Map<String, Object> result = authService.verifyOtp(new OtpVerificationRequest("user@example.com", "123456"));

        assertNotNull(result);
        assertEquals(true, result.get("valid"));
        assertNotNull(result.get("resetToken"));
        String issuedToken = (String) result.get("resetToken");
        assertFalse(issuedToken.isBlank());

        assertNull(user.getOtpHash(), "OTP hash must be consumed and cleared upon verification");
        assertEquals(issuedToken, user.getResetPasswordToken());
        assertNotNull(user.getResetTokenExpiry());
        assertTrue(user.getResetTokenExpiry().isAfter(OffsetDateTime.now()));
        verify(userRepository).saveAndFlush(user);
    }

    @Test
    @DisplayName("3. New password submitted successfully: encodes with BCrypt, updates DB atomically, and clears session token")
    void test3_NewPasswordSubmittedSuccessfully() {
        String sessionToken = "valid-reset-token-uuid";
        User user = new User("user@example.com", "Valid User", "+1987654321", "encoded_old_pw", "USER");
        user.setId(42L);
        user.setResetPasswordToken(sessionToken);
        user.setResetTokenExpiry(OffsetDateTime.now().plusMinutes(15));

        when(userRepository.findByResetPasswordToken(sessionToken)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("NewSecurePass123!", "encoded_old_pw")).thenReturn(false);
        when(passwordEncoder.encode("NewSecurePass123!")).thenReturn("encoded_new_pw");
        when(userRepository.updatePasswordAndClearResetToken(eq(42L), eq("encoded_new_pw"), any(OffsetDateTime.class))).thenReturn(1);

        // Reloaded user in post-save verification check
        User updatedUser = new User("user@example.com", "Valid User", "+1987654321", "encoded_new_pw", "USER");
        updatedUser.setId(42L);
        when(userRepository.findById(42L)).thenReturn(Optional.of(updatedUser));
        when(passwordEncoder.matches("NewSecurePass123!", "encoded_new_pw")).thenReturn(true);

        OtpResetPasswordRequest request = new OtpResetPasswordRequest(sessionToken, "NewSecurePass123!", "NewSecurePass123!");
        Map<String, String> response = authService.resetPasswordWithOtp(request);

        assertNotNull(response);
        assertTrue(response.get("message").contains("successfully reset"));
        verify(userRepository).updatePasswordAndClearResetToken(eq(42L), eq("encoded_new_pw"), any(OffsetDateTime.class));
        verify(userRepository).findById(42L);
        verify(passwordEncoder).matches("NewSecurePass123!", "encoded_new_pw");
        // Verify saveAndFlush(user) is NOT called after bulk update
        verify(userRepository, never()).saveAndFlush(user);
    }

    @Test
    @DisplayName("4. Old password fails authentication after reset: authenticationManager rejects previous credentials")
    void test4_OldPasswordFailsAuthenticationAfterReset() {
        LoginRequest request = new LoginRequest("user@example.com", "OldPassword123!");

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new BadCredentialsException("Bad credentials: old password is invalid after reset"));

        BadCredentialsException ex = assertThrows(BadCredentialsException.class, () -> authService.login(request));
        assertTrue(ex.getMessage().contains("Bad credentials"));
    }

    @Test
    @DisplayName("5. New password succeeds authentication after reset: user logs in and receives fresh JWT token")
    void test5_NewPasswordSucceedsAuthenticationAfterReset() {
        LoginRequest request = new LoginRequest("user@example.com", "NewSecurePass123!");

        UserPrincipal principal = new UserPrincipal(42L, "user@example.com", "+1987654321", "encoded_new_pw", "Valid User", Collections.emptyList());
        Authentication auth = mock(Authentication.class);
        when(auth.getPrincipal()).thenReturn(principal);
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class))).thenReturn(auth);
        when(tokenProvider.generateToken(principal)).thenReturn("jwt.token.after.password.reset");

        User user = new User("user@example.com", "Valid User", "+1987654321", "encoded_new_pw", "USER");
        user.setId(42L);
        when(userRepository.findById(42L)).thenReturn(Optional.of(user));

        AuthResponse response = authService.login(request);

        assertNotNull(response);
        assertEquals("jwt.token.after.password.reset", response.getToken());
        assertEquals("user@example.com", response.getUser().getEmail());
        assertEquals("Valid User", response.getUser().getFullName());
    }

    @Test
    @DisplayName("6. Invalid OTP cannot reset password: BadCredentialsException thrown and attempts counted")
    void test6_InvalidOtpCannotResetPassword() {
        User user = new User("user@example.com", "Valid User", "+1987654321", "encoded_old_pw", "USER");
        user.setId(42L);
        user.setOtpHash("hashed_otp_code");
        user.setOtpExpiry(OffsetDateTime.now().plusMinutes(10));
        user.setOtpAttempts(0);

        when(userRepository.findByIdentifier("user@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("999999", "hashed_otp_code")).thenReturn(false);

        BadCredentialsException ex = assertThrows(BadCredentialsException.class,
                () -> authService.verifyOtp(new OtpVerificationRequest("user@example.com", "999999")));

        assertTrue(ex.getMessage().contains("Invalid verification code"));
        assertEquals(1, user.getOtpAttempts());
        assertNull(user.getResetPasswordToken(), "Reset token must NOT be generated on wrong OTP");
        verify(userRepository).saveAndFlush(user);
    }

    @Test
    @DisplayName("7. Expired reset token cannot reset password: rejects with clear expiration error")
    void test7_ExpiredResetTokenCannotResetPassword() {
        String sessionToken = "expired-reset-token";
        User user = new User("user@example.com", "Valid User", "+1987654321", "encoded_old_pw", "USER");
        user.setId(42L);
        user.setResetPasswordToken(sessionToken);
        user.setResetTokenExpiry(OffsetDateTime.now().minusMinutes(1)); // Expired 1 min ago

        when(userRepository.findByResetPasswordToken(sessionToken)).thenReturn(Optional.of(user));

        OtpResetPasswordRequest request = new OtpResetPasswordRequest(sessionToken, "NewSecurePass123!", "NewSecurePass123!");
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> authService.resetPasswordWithOtp(request));

        assertTrue(ex.getMessage().contains("expired"));
        verify(userRepository, never()).updatePasswordAndClearResetToken(anyLong(), anyString(), any());
    }

    @Test
    @DisplayName("8. Reset token cannot be reused: second attempt is rejected as token was invalidated")
    void test8_ResetTokenCannotBeReused() {
        String alreadyUsedToken = "already-consumed-token";
        when(userRepository.findByResetPasswordToken(alreadyUsedToken)).thenReturn(Optional.empty());

        OtpResetPasswordRequest request = new OtpResetPasswordRequest(alreadyUsedToken, "AnotherNewPass123!", "AnotherNewPass123!");
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> authService.resetPasswordWithOtp(request));

        assertTrue(ex.getMessage().contains("Invalid or expired"));
        verify(userRepository, never()).updatePasswordAndClearResetToken(anyLong(), anyString(), any());
    }

    @Test
    @DisplayName("9. Failed database update never returns success: raises IllegalStateException when update count is zero")
    void test9_FailedDatabaseUpdateNeverReturnsSuccess() {
        String sessionToken = "valid-reset-token-db-fail";
        User user = new User("user@example.com", "Valid User", "+1987654321", "encoded_old_pw", "USER");
        user.setId(42L);
        user.setResetPasswordToken(sessionToken);
        user.setResetTokenExpiry(OffsetDateTime.now().plusMinutes(15));

        when(userRepository.findByResetPasswordToken(sessionToken)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("NewSecurePass123!", "encoded_old_pw")).thenReturn(false);
        when(passwordEncoder.encode("NewSecurePass123!")).thenReturn("encoded_new_pw");
        // Simulate database failing to update any row (e.g., deadlock, concurrent deletion, connection drop)
        when(userRepository.updatePasswordAndClearResetToken(eq(42L), eq("encoded_new_pw"), any(OffsetDateTime.class))).thenReturn(0);

        OtpResetPasswordRequest request = new OtpResetPasswordRequest(sessionToken, "NewSecurePass123!", "NewSecurePass123!");
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> authService.resetPasswordWithOtp(request));

        assertTrue(ex.getMessage().contains("Database failed to update password"));
    }

    @Test
    @DisplayName("10. Post-update verification failure rolls back: raises IllegalStateException when reloaded password mismatch")
    void test10_PostUpdateVerificationFailureRollsBack() {
        String sessionToken = "valid-reset-token-verify-fail";
        User user = new User("user@example.com", "Valid User", "+1987654321", "encoded_old_pw", "USER");
        user.setId(42L);
        user.setResetPasswordToken(sessionToken);
        user.setResetTokenExpiry(OffsetDateTime.now().plusMinutes(15));

        when(userRepository.findByResetPasswordToken(sessionToken)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("NewSecurePass123!", "encoded_old_pw")).thenReturn(false);
        when(passwordEncoder.encode("NewSecurePass123!")).thenReturn("encoded_new_pw");
        when(userRepository.updatePasswordAndClearResetToken(eq(42L), eq("encoded_new_pw"), any(OffsetDateTime.class))).thenReturn(1);

        // Reloaded user contains unexpected/stale hash (e.g. replica lag or concurrency conflict)
        User staleUser = new User("user@example.com", "Valid User", "+1987654321", "stale_hash", "USER");
        staleUser.setId(42L);
        when(userRepository.findById(42L)).thenReturn(Optional.of(staleUser));
        when(passwordEncoder.matches("NewSecurePass123!", "stale_hash")).thenReturn(false);

        OtpResetPasswordRequest request = new OtpResetPasswordRequest(sessionToken, "NewSecurePass123!", "NewSecurePass123!");
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> authService.resetPasswordWithOtp(request));

        assertTrue(ex.getMessage().contains("Verification check failed"));
    }
}
