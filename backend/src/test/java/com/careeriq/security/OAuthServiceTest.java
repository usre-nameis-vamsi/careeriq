package com.careeriq.security;

import com.careeriq.security.dto.OAuthExchangeRequest;
import com.careeriq.security.dto.OAuthStatusResponse;
import com.careeriq.security.dto.OAuthUrlResponse;
import com.careeriq.user.User;
import com.careeriq.user.UserProfileRepository;
import com.careeriq.user.UserPreferencesRepository;
import com.careeriq.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OAuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserProfileRepository userProfileRepository;

    @Mock
    private UserPreferencesRepository userPreferencesRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtTokenProvider tokenProvider;

    private OAuthProperties oauthProperties;
    private OAuthService oauthService;

    @BeforeEach
    void setUp() {
        oauthProperties = new OAuthProperties();
        oauthProperties.setRedirectBaseUri("http://localhost:4200");

        OAuthProperties.ProviderConfig google = new OAuthProperties.ProviderConfig();
        google.setClientId("test-google-client-id");
        google.setClientSecret("test-google-client-secret");
        oauthProperties.setGoogle(google);

        OAuthProperties.ProviderConfig github = new OAuthProperties.ProviderConfig();
        github.setClientId("test-github-client-id");
        github.setClientSecret("test-github-client-secret");
        oauthProperties.setGithub(github);

        oauthService = new OAuthService(
                oauthProperties,
                userRepository,
                userProfileRepository,
                userPreferencesRepository,
                passwordEncoder,
                tokenProvider,
                "http://localhost:4200"
        );
    }

    @Nested
    @DisplayName("Provider Status Tests")
    class StatusTests {

        @Test
        @DisplayName("Returns configured true when credentials are provided")
        void testStatusConfigured() {
            OAuthStatusResponse status = oauthService.getStatus();
            assertTrue(status.isGoogleConfigured());
            assertTrue(status.isGithubConfigured());
        }

        @Test
        @DisplayName("Returns configured false when placeholder or blank credentials")
        void testStatusUnconfigured() {
            oauthProperties.getGoogle().setClientId("your_google_client_id_here");
            oauthProperties.getGithub().setClientId("");

            OAuthStatusResponse status = oauthService.getStatus();
            assertFalse(status.isGoogleConfigured());
            assertFalse(status.isGithubConfigured());
        }
    }

    @Nested
    @DisplayName("Authorization URL Generation Tests")
    class AuthorizationUrlTests {

        @Test
        @DisplayName("Google authorization URL uses frontend /auth/callback and generates state")
        void testGoogleAuthorizationUrl() {
            OAuthUrlResponse response = oauthService.getAuthorizationUrl("google");

            assertTrue(response.isConfigured());
            assertEquals("google", response.getProvider());
            assertNotNull(response.getAuthorizationUrl());
            assertTrue(response.getAuthorizationUrl().contains("https://accounts.google.com/o/oauth2/v2/auth"));
            assertTrue(response.getAuthorizationUrl().contains("client_id=test-google-client-id"));
            assertTrue(response.getAuthorizationUrl().contains("redirect_uri=http%3A%2F%2Flocalhost%3A4200%2Fauth%2Fcallback")
                    || response.getAuthorizationUrl().contains("redirect_uri=http://localhost:4200/auth/callback"));
            assertTrue(response.getAuthorizationUrl().contains("state="));
        }

        @Test
        @DisplayName("GitHub authorization URL uses frontend /auth/callback and generates state")
        void testGithubAuthorizationUrl() {
            OAuthUrlResponse response = oauthService.getAuthorizationUrl("github");

            assertTrue(response.isConfigured());
            assertEquals("github", response.getProvider());
            assertNotNull(response.getAuthorizationUrl());
            assertTrue(response.getAuthorizationUrl().contains("https://github.com/login/oauth/authorize"));
            assertTrue(response.getAuthorizationUrl().contains("client_id=test-github-client-id"));
            assertTrue(response.getAuthorizationUrl().contains("redirect_uri=http%3A%2F%2Flocalhost%3A4200%2Fauth%2Fcallback")
                    || response.getAuthorizationUrl().contains("redirect_uri=http://localhost:4200/auth/callback"));
            assertTrue(response.getAuthorizationUrl().contains("state="));
        }

        @Test
        @DisplayName("Returns error for unconfigured provider")
        void testUnconfiguredProviderUrl() {
            oauthProperties.getGoogle().setClientId("");
            OAuthUrlResponse response = oauthService.getAuthorizationUrl("google");

            assertFalse(response.isConfigured());
            assertNull(response.getAuthorizationUrl());
            assertTrue(response.getMessage().contains("not configured"));
        }

        @Test
        @DisplayName("Returns error for unsupported provider")
        void testUnsupportedProviderUrl() {
            OAuthUrlResponse response = oauthService.getAuthorizationUrl("facebook");
            assertFalse(response.isConfigured());
            assertNull(response.getAuthorizationUrl());
            assertTrue(response.getMessage().contains("Unsupported"));
        }
    }

    @Nested
    @DisplayName("Exchange State Validation & Single-Use CSRF Defense")
    class ExchangeValidationTests {

        @Test
        @DisplayName("Throws exception if authorization code is missing or blank")
        void testMissingCode() {
            OAuthExchangeRequest request = new OAuthExchangeRequest("", "valid-state");
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> oauthService.exchangeCode("google", request));
            assertTrue(ex.getMessage().contains("Authorization code is required"));
        }

        @Test
        @DisplayName("Throws exception if state parameter is missing or blank")
        void testMissingState() {
            OAuthExchangeRequest request = new OAuthExchangeRequest("valid-code", "");
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> oauthService.exchangeCode("google", request));
            assertTrue(ex.getMessage().contains("OAuth state parameter is required"));
        }

        @Test
        @DisplayName("Throws exception for unknown or non-existent state")
        void testUnknownState() {
            OAuthExchangeRequest request = new OAuthExchangeRequest("valid-code", "non-existent-state");
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> oauthService.exchangeCode("google", request));
            assertTrue(ex.getMessage().contains("Invalid or already used"));
        }

        @Test
        @DisplayName("Throws exception when state is expired")
        void testExpiredState() {
            String state = "expired-state";
            oauthService.putStateForTest(state, "google", Instant.now().minus(Duration.ofMinutes(1)));

            OAuthExchangeRequest request = new OAuthExchangeRequest("valid-code", state);
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> oauthService.exchangeCode("google", request));
            assertTrue(ex.getMessage().contains("expired") || ex.getMessage().contains("Invalid or already used"));
        }

        @Test
        @DisplayName("State is strictly single-use and cannot be replayed")
        void testSingleUseStateReplayDefense() {
            String state = "single-use-state";
            oauthService.putStateForTest(state, "google", Instant.now().plus(Duration.ofMinutes(5)));

            assertNotNull(oauthService.getStateForTest(state));

            OAuthExchangeRequest request = new OAuthExchangeRequest("code-123", state);

            // First attempt consumes state; will fail on network call, which is expected here
            assertThrows(Exception.class, () -> oauthService.exchangeCode("google", request));

            // Verify state was atomically removed from the state store
            assertNull(oauthService.getStateForTest(state));

            // Second replay attempt must fail with "Invalid or already used"
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> oauthService.exchangeCode("google", request));
            assertTrue(ex.getMessage().contains("Invalid or already used"));
        }

        @Test
        @DisplayName("Throws exception on provider mismatch (state generated for google, exchange with github)")
        void testProviderMismatch() {
            String state = "mismatch-state";
            oauthService.putStateForTest(state, "google", Instant.now().plus(Duration.ofMinutes(5)));

            OAuthExchangeRequest request = new OAuthExchangeRequest("code-123", state, "github");
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> oauthService.exchangeCode("github", request));
            assertTrue(ex.getMessage().contains("provider mismatch"));
        }
    }

    @Nested
    @DisplayName("Legacy Callback Redirect Security Tests")
    class LegacyCallbackSecurityTests {

        @Test
        @DisplayName("Error redirect sends user to /auth/callback with error message and NO tokens")
        void testErrorRedirectContainsNoTokens() {
            String redirect = oauthService.handleCallback("github", null, null, "access_denied");
            assertTrue(redirect.startsWith("http://localhost:4200/auth/callback?error="));
            assertFalse(redirect.contains("oauthToken"));
            assertFalse(redirect.contains("Bearer"));
        }

        @Test
        @DisplayName("Callback redirect forwards code and state to frontend /auth/callback with NO tokens in URL")
        void testCallbackRedirectContainsNoJwt() {
            String redirect = oauthService.handleCallback("google", "auth-code-123", "state-abc", null);
            assertTrue(redirect.startsWith("http://localhost:4200/auth/callback?code=auth-code-123&state=state-abc&provider=google"));
            assertFalse(redirect.contains("oauthToken"));
            assertFalse(redirect.contains("eyJ")); // Common JWT prefix
        }
    }

    @Nested
    @DisplayName("Callback URI Generation Tests")
    class CallbackUriTests {

        @Test
        @DisplayName("buildCallbackUri resolves to /auth/callback on frontend host")
        void testBuildCallbackUri() {
            String uri = oauthService.buildCallbackUri("google");
            assertEquals("http://localhost:4200/auth/callback", uri);
        }

        @Test
        @DisplayName("buildCallbackUri respects configured production frontend URI")
        void testProductionCallbackUri() {
            oauthProperties.setRedirectBaseUri("https://careeriq-frontend-a984.onrender.com");
            String uri = oauthService.buildCallbackUri("github");
            assertEquals("https://careeriq-frontend-a984.onrender.com/auth/callback", uri);
        }
    }
}
