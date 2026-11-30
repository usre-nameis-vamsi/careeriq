package com.careeriq.security;

import com.careeriq.security.dto.AuthResponse;
import com.careeriq.security.dto.OAuthExchangeRequest;
import com.careeriq.security.dto.OAuthStatusResponse;
import com.careeriq.security.dto.OAuthUrlResponse;
import com.careeriq.security.dto.UserDto;
import com.careeriq.user.User;
import com.careeriq.user.UserProfile;
import com.careeriq.user.UserProfileRepository;
import com.careeriq.user.UserPreferences;
import com.careeriq.user.UserPreferencesRepository;
import com.careeriq.user.UserRepository;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class OAuthService {

    private static final Logger log = LoggerFactory.getLogger(OAuthService.class);

    private final OAuthProperties oauthProperties;
    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final UserPreferencesRepository userPreferencesRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final String frontendUrl;
    private final RestClient restClient;

    public record OAuthState(String provider, Instant expiresAt) {}

    // In-memory state store with 10-minute expiry for CSRF defense
    private final Map<String, OAuthState> stateStore = new ConcurrentHashMap<>();

    public OAuthService(
            OAuthProperties oauthProperties,
            UserRepository userRepository,
            UserProfileRepository userProfileRepository,
            UserPreferencesRepository userPreferencesRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider tokenProvider,
            @Value("${app.mail.frontend-url:http://localhost:4200}") String frontendUrl
    ) {
        this.oauthProperties = oauthProperties;
        this.userRepository = userRepository;
        this.userProfileRepository = userProfileRepository;
        this.userPreferencesRepository = userPreferencesRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenProvider = tokenProvider;
        this.frontendUrl = frontendUrl != null && !frontendUrl.isBlank()
                ? frontendUrl.replaceAll("/+$", "")
                : "http://localhost:4200";

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(Duration.ofSeconds(15));
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    public OAuthStatusResponse getStatus() {
        return new OAuthStatusResponse(
                oauthProperties.getGoogle().isConfigured(),
                oauthProperties.getGithub().isConfigured()
        );
    }

    public OAuthUrlResponse getAuthorizationUrl(String provider) {
        if (provider == null) {
            return new OAuthUrlResponse(false, "unknown", null, "Provider parameter is required.");
        }

        String normalizedProvider = provider.trim().toLowerCase();
        cleanExpiredStates();

        if ("google".equals(normalizedProvider)) {
            if (!oauthProperties.getGoogle().isConfigured()) {
                return new OAuthUrlResponse(
                        false,
                        "google",
                        null,
                        "Google OAuth is not configured on this server. Please set GOOGLE_CLIENT_ID and GOOGLE_CLIENT_SECRET."
                );
            }
            String state = UUID.randomUUID().toString();
            stateStore.put(state, new OAuthState("google", Instant.now().plus(Duration.ofMinutes(10))));
            String redirectUri = buildCallbackUri("google");

            String url = UriComponentsBuilder.fromUriString("https://accounts.google.com/o/oauth2/v2/auth")
                    .queryParam("client_id", oauthProperties.getGoogle().getClientId())
                    .queryParam("redirect_uri", redirectUri)
                    .queryParam("response_type", "code")
                    .queryParam("scope", "openid email profile")
                    .queryParam("state", state)
                    .queryParam("access_type", "online")
                    .queryParam("prompt", "select_account")
                    .build().toUriString();

            return new OAuthUrlResponse(true, "google", url, "Google authorization URL generated successfully.");

        } else if ("github".equals(normalizedProvider)) {
            if (!oauthProperties.getGithub().isConfigured()) {
                return new OAuthUrlResponse(
                        false,
                        "github",
                        null,
                        "GitHub OAuth is not configured on this server. Please set GITHUB_CLIENT_ID and GITHUB_CLIENT_SECRET."
                );
            }
            String state = UUID.randomUUID().toString();
            stateStore.put(state, new OAuthState("github", Instant.now().plus(Duration.ofMinutes(10))));
            String redirectUri = buildCallbackUri("github");

            String url = UriComponentsBuilder.fromUriString("https://github.com/login/oauth/authorize")
                    .queryParam("client_id", oauthProperties.getGithub().getClientId())
                    .queryParam("redirect_uri", redirectUri)
                    .queryParam("scope", "read:user user:email")
                    .queryParam("state", state)
                    .build().toUriString();

            return new OAuthUrlResponse(true, "github", url, "GitHub authorization URL generated successfully.");
        }

        return new OAuthUrlResponse(false, normalizedProvider, null, "Unsupported OAuth provider: " + provider);
    }

    @Transactional
    public AuthResponse exchangeCode(String provider, OAuthExchangeRequest request) {
        if (request == null || request.getCode() == null || request.getCode().isBlank()) {
            throw new IllegalArgumentException("Authorization code is required.");
        }
        if (request.getState() == null || request.getState().isBlank()) {
            throw new IllegalArgumentException("OAuth state parameter is required.");
        }

        cleanExpiredStates();

        // Atomically remove state so it is strictly single-use
        OAuthState oAuthState = stateStore.remove(request.getState().trim());
        if (oAuthState == null) {
            throw new IllegalArgumentException("Invalid or already used OAuth session. Please try signing in again.");
        }

        if (Instant.now().isAfter(oAuthState.expiresAt())) {
            throw new IllegalArgumentException("OAuth session has expired. Please try signing in again.");
        }

        String stateProvider = oAuthState.provider().trim().toLowerCase();
        String targetProvider = provider != null && !provider.isBlank() ? provider.trim().toLowerCase() : null;
        if (targetProvider == null && request.getProvider() != null && !request.getProvider().isBlank()) {
            targetProvider = request.getProvider().trim().toLowerCase();
        }

        if (targetProvider != null && !stateProvider.equalsIgnoreCase(targetProvider)) {
            throw new IllegalArgumentException("OAuth provider mismatch between session and request.");
        }

        String effectiveProvider = stateProvider;
        OAuthUserInfo userInfo;
        try {
            if ("google".equalsIgnoreCase(effectiveProvider)) {
                userInfo = exchangeGoogleCode(request.getCode().trim());
            } else if ("github".equalsIgnoreCase(effectiveProvider)) {
                userInfo = exchangeGithubCode(request.getCode().trim());
            } else {
                throw new IllegalArgumentException("Unsupported OAuth provider: " + effectiveProvider);
            }
        } catch (Exception e) {
            log.error("Failed to exchange OAuth code for provider '{}': {}", effectiveProvider, e.getMessage(), e);
            throw new IllegalArgumentException("OAuth provider token exchange failed: " + e.getMessage());
        }

        if (userInfo == null || userInfo.email() == null || userInfo.email().isBlank()) {
            throw new IllegalArgumentException("Could not retrieve a verified email from " + effectiveProvider + ".");
        }

        if (!userInfo.emailVerified()) {
            throw new IllegalArgumentException("Your " + effectiveProvider + " email address is not verified.");
        }

        User user = findOrCreateOAuthUser(userInfo, effectiveProvider);
        UserPrincipal principal = UserPrincipal.create(user);
        String jwtToken = tokenProvider.generateToken(principal);

        return new AuthResponse(jwtToken, toDto(user));
    }

    private UserDto toDto(User user) {
        return new UserDto(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getMobileNumber(),
                user.getRole()
        );
    }

    @Transactional
    public String handleCallback(String provider, String code, String state, String error) {
        String normalizedProvider = provider != null ? provider.trim().toLowerCase() : "unknown";

        if (error != null && !error.isBlank()) {
            log.warn("OAuth provider '{}' returned error: {}", normalizedProvider, error);
            return frontendUrl + "/auth/callback?error=" + URLEncoder.encode("Authentication was cancelled or denied by provider.", StandardCharsets.UTF_8);
        }

        if (code == null || code.isBlank() || state == null || state.isBlank()) {
            return frontendUrl + "/auth/callback?error=" + URLEncoder.encode("Missing authorization code or state parameter.", StandardCharsets.UTF_8);
        }

        // Forward to frontend callback route WITHOUT exposing JWT tokens in URL parameters
        return frontendUrl + "/auth/callback?code=" + URLEncoder.encode(code, StandardCharsets.UTF_8)
                + "&state=" + URLEncoder.encode(state, StandardCharsets.UTF_8)
                + "&provider=" + URLEncoder.encode(normalizedProvider, StandardCharsets.UTF_8);
    }

    private OAuthUserInfo exchangeGoogleCode(String code) {
        String redirectUri = buildCallbackUri("google");

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("code", code);
        form.add("client_id", oauthProperties.getGoogle().getClientId());
        form.add("client_secret", oauthProperties.getGoogle().getClientSecret());
        form.add("redirect_uri", redirectUri);
        form.add("grant_type", "authorization_code");

        GoogleTokenResponse tokenResponse = restClient.post()
                .uri("https://oauth2.googleapis.com/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .accept(MediaType.APPLICATION_JSON)
                .body(form)
                .retrieve()
                .body(GoogleTokenResponse.class);

        if (tokenResponse == null || tokenResponse.accessToken == null) {
            throw new IllegalStateException("Failed to obtain Google access token");
        }

        GoogleUserInfo userinfo = restClient.get()
                .uri("https://www.googleapis.com/oauth2/v3/userinfo")
                .header("Authorization", "Bearer " + tokenResponse.accessToken)
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(GoogleUserInfo.class);

        if (userinfo == null || userinfo.email == null) {
            throw new IllegalStateException("Failed to retrieve Google user profile");
        }

        return new OAuthUserInfo(
                userinfo.sub,
                userinfo.email.toLowerCase().trim(),
                userinfo.name != null && !userinfo.name.isBlank() ? userinfo.name.trim() : userinfo.email.split("@")[0],
                Boolean.TRUE.equals(userinfo.emailVerified)
        );
    }

    private OAuthUserInfo exchangeGithubCode(String code) {
        String redirectUri = buildCallbackUri("github");

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("code", code);
        form.add("client_id", oauthProperties.getGithub().getClientId());
        form.add("client_secret", oauthProperties.getGithub().getClientSecret());
        form.add("redirect_uri", redirectUri);

        GithubTokenResponse tokenResponse = restClient.post()
                .uri("https://github.com/login/oauth/access_token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .accept(MediaType.APPLICATION_JSON)
                .body(form)
                .retrieve()
                .body(GithubTokenResponse.class);

        if (tokenResponse == null || tokenResponse.accessToken == null) {
            throw new IllegalStateException("Failed to obtain GitHub access token");
        }

        GithubUser userinfo = restClient.get()
                .uri("https://api.github.com/user")
                .header("Authorization", "Bearer " + tokenResponse.accessToken)
                .header("User-Agent", "CareerIQ-OAuth")
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(GithubUser.class);

        if (userinfo == null) {
            throw new IllegalStateException("Failed to retrieve GitHub profile");
        }

        String email = userinfo.email;
        boolean verified = false;

        // If primary email is public and present
        if (email != null && !email.isBlank()) {
            verified = true;
        } else {
            // Fetch user emails from GitHub email API
            try {
                GithubEmailItem[] emails = restClient.get()
                        .uri("https://api.github.com/user/emails")
                        .header("Authorization", "Bearer " + tokenResponse.accessToken)
                        .header("User-Agent", "CareerIQ-OAuth")
                        .accept(MediaType.APPLICATION_JSON)
                        .retrieve()
                        .body(GithubEmailItem[].class);

                if (emails != null) {
                    for (GithubEmailItem item : emails) {
                        if (item.verified && item.primary) {
                            email = item.email;
                            verified = true;
                            break;
                        }
                    }
                    if (email == null) {
                        for (GithubEmailItem item : emails) {
                            if (item.verified) {
                                email = item.email;
                                verified = true;
                                break;
                            }
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("Could not retrieve secondary GitHub emails: {}", e.getMessage());
            }
        }

        String displayName = userinfo.name != null && !userinfo.name.isBlank()
                ? userinfo.name.trim()
                : (userinfo.login != null ? userinfo.login.trim() : (email != null ? email.split("@")[0] : "GitHub User"));

        return new OAuthUserInfo(
                String.valueOf(userinfo.id),
                email != null ? email.toLowerCase().trim() : null,
                displayName,
                verified
        );
    }

    private User findOrCreateOAuthUser(OAuthUserInfo info, String provider) {
        String email = info.email().toLowerCase().trim();
        Optional<User> existing = userRepository.findByEmailIgnoreCase(email);

        if (existing.isPresent()) {
            User user = existing.get();
            // Securely link provider if not linked
            if (user.getAuthProvider() == null || "LOCAL".equalsIgnoreCase(user.getAuthProvider())) {
                user.setAuthProvider(provider.toUpperCase());
                user.setProviderId(info.providerId());
                user = userRepository.save(user);
            }
            return user;
        }

        // Create new CareerIQ account
        User newUser = new User();
        newUser.setEmail(email);
        newUser.setFullName(info.name());
        newUser.setRole("USER");
        newUser.setAuthProvider(provider.toUpperCase());
        newUser.setProviderId(info.providerId());
        newUser.setPassword(passwordEncoder.encode(UUID.randomUUID().toString())); // Non-guessable random password
        User savedUser = userRepository.save(newUser);

        try {
            if (userProfileRepository != null) {
                UserProfile profile = new UserProfile();
                profile.setUser(savedUser);
                profile.setHeadline("CareerIQ Member");
                userProfileRepository.save(profile);
            }
            if (userPreferencesRepository != null) {
                UserPreferences prefs = new UserPreferences();
                prefs.setUser(savedUser);
                userPreferencesRepository.save(prefs);
            }
        } catch (Exception e) {
            log.warn("Non-critical failure initializing profile/preferences for OAuth user: {}", e.getMessage());
        }

        return savedUser;
    }

    public String buildCallbackUri(String provider) {
        String base = oauthProperties.getRedirectBaseUri();
        if (base == null || base.isBlank()) {
            base = frontendUrl != null && !frontendUrl.isBlank() ? frontendUrl : "http://localhost:4200";
        }
        return base.replaceAll("/+$", "") + "/auth/callback";
    }

    private void cleanExpiredStates() {
        Instant now = Instant.now();
        stateStore.entrySet().removeIf(entry -> now.isAfter(entry.getValue().expiresAt()));
    }

    void putStateForTest(String state, String provider, Instant expiresAt) {
        stateStore.put(state, new OAuthState(provider, expiresAt));
    }

    OAuthState getStateForTest(String state) {
        return stateStore.get(state);
    }

    public record OAuthUserInfo(String providerId, String email, String name, boolean emailVerified) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class GoogleTokenResponse {
        @JsonProperty("access_token")
        public String accessToken;
        @JsonProperty("id_token")
        public String idToken;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class GoogleUserInfo {
        public String sub;
        public String name;
        public String email;
        @JsonProperty("email_verified")
        public Boolean emailVerified;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class GithubTokenResponse {
        @JsonProperty("access_token")
        public String accessToken;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class GithubUser {
        public Long id;
        public String login;
        public String name;
        public String email;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class GithubEmailItem {
        public String email;
        public boolean primary;
        public boolean verified;
    }
}
