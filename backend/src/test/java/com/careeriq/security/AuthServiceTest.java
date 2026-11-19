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
    @DisplayName("Should dispatch email and omit resetToken in production profile")
    void testForgotPasswordInProduction() {
        com.careeriq.security.service.EmailService mockEmail = mock(com.careeriq.security.service.EmailService.class);
        authService.setEmailService(mockEmail);

        org.springframework.mock.env.MockEnvironment prodEnv = new org.springframework.mock.env.MockEnvironment();
        prodEnv.setActiveProfiles("prod");
        org.springframework.test.util.ReflectionTestUtils.setField(authService, "env", prodEnv);

        User user = new User("jane@example.com", "Jane Doe", "+12345", "hash", "USER");
        user.setId(5L);
        when(userRepository.findByIdentifier("jane@example.com")).thenReturn(Optional.of(user));

        Map<String, String> result = authService.forgotPassword(new ForgotPasswordRequest("jane@example.com"));

        assertNotNull(result);
        assertNull(result.get("resetToken"), "Production response must NEVER leak resetToken");
        assertTrue(result.get("message").contains("password reset instructions have been generated"));

        verify(mockEmail).sendPasswordResetEmail(eq("jane@example.com"), eq("Jane Doe"), anyString());
        verify(userRepository).save(user);
        assertNotNull(user.getResetPasswordToken());
    }

    @Test
    @DisplayName("Should dispatch email and include resetToken in development profile")
    void testForgotPasswordInDevelopment() {
        com.careeriq.security.service.EmailService mockEmail = mock(com.careeriq.security.service.EmailService.class);
        authService.setEmailService(mockEmail);

        org.springframework.mock.env.MockEnvironment devEnv = new org.springframework.mock.env.MockEnvironment();
        devEnv.setActiveProfiles("dev");
        org.springframework.test.util.ReflectionTestUtils.setField(authService, "env", devEnv);

        User user = new User("dev@example.com", "Dev User", "+12345", "hash", "USER");
        user.setId(8L);
        when(userRepository.findByIdentifier("dev@example.com")).thenReturn(Optional.of(user));

        Map<String, String> result = authService.forgotPassword(new ForgotPasswordRequest("dev@example.com"));

        assertNotNull(result);
        assertNotNull(result.get("resetToken"), "Dev response should include resetToken for developer convenience");
        verify(mockEmail).sendPasswordResetEmail(eq("dev@example.com"), eq("Dev User"), eq(result.get("resetToken")));
    }
}
