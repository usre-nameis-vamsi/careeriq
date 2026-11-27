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
        verify(userRepository).save(user);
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
        verify(userRepository).save(user);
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
        verify(userRepository, never()).save(user);
    }
}
