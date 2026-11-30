package com.careeriq.security;

import com.careeriq.security.dto.*;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.view.RedirectView;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final OAuthService oauthService;

    @Autowired
    public AuthController(AuthService authService, @Autowired(required = false) OAuthService oauthService) {
        this.authService = authService;
        this.oauthService = oauthService;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        AuthResponse response = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        AuthResponse response = authService.login(request);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/me")
    public ResponseEntity<UserDto> getCurrentUser(@AuthenticationPrincipal UserPrincipal principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        UserDto user = authService.getCurrentUser(principal);
        return ResponseEntity.ok(user);
    }

    @PutMapping("/profile")
    public ResponseEntity<UserDto> updateProfile(@AuthenticationPrincipal UserPrincipal principal,
                                                 @Valid @RequestBody ProfileUpdateRequest request) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        UserDto updated = authService.updateProfile(principal, request);
        return ResponseEntity.ok(updated);
    }

    @GetMapping("/profile-full")
    public ResponseEntity<UserProfileFullDto> getFullProfile(@AuthenticationPrincipal UserPrincipal principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        UserProfileFullDto profile = authService.getFullProfile(principal);
        return ResponseEntity.ok(profile);
    }

    @PutMapping("/profile-full")
    public ResponseEntity<UserProfileFullDto> updateFullProfile(@AuthenticationPrincipal UserPrincipal principal,
                                                                @Valid @RequestBody UserProfileUpdateRequest request) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        UserProfileFullDto profile = authService.updateFullProfile(principal, request);
        return ResponseEntity.ok(profile);
    }

    @GetMapping("/preferences")
    public ResponseEntity<UserPreferencesDto> getPreferences(@AuthenticationPrincipal UserPrincipal principal) {
        UserPreferencesDto prefs = authService.getPreferences(principal);
        return ResponseEntity.ok(prefs);
    }

    @PutMapping("/preferences")
    public ResponseEntity<UserPreferencesDto> updatePreferences(@AuthenticationPrincipal UserPrincipal principal,
                                                                @RequestBody UserPreferencesDto dto) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        UserPreferencesDto updated = authService.updatePreferences(principal, dto);
        return ResponseEntity.ok(updated);
    }

    @PostMapping("/change-password")
    public ResponseEntity<Map<String, String>> changePassword(@AuthenticationPrincipal UserPrincipal principal,
                                                              @Valid @RequestBody ChangePasswordRequest request) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        Map<String, String> result = authService.changePassword(principal, request);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<Map<String, Object>> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        Map<String, Object> result = authService.requestPasswordResetOtp(request);
        String status = (String) result.get("status");
        if ("DELIVERY_FAILED".equals(status)) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(result);
        }
        if ("COOLDOWN".equals(status)) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(result);
        }
        if ("UNSUPPORTED".equals(status)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(result);
        }
        return ResponseEntity.ok(result);
    }

    @PostMapping("/verify-otp")
    public ResponseEntity<Map<String, Object>> verifyOtp(@Valid @RequestBody OtpVerificationRequest request) {
        Map<String, Object> result = authService.verifyOtp(request);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Map<String, String>> resetPassword(@Valid @RequestBody OtpResetPasswordRequest request) {
        Map<String, String> result = authService.resetPasswordWithOtp(request);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/oauth2/status")
    public ResponseEntity<OAuthStatusResponse> getOAuthStatus() {
        if (oauthService == null) {
            return ResponseEntity.ok(new OAuthStatusResponse(false, false));
        }
        return ResponseEntity.ok(oauthService.getStatus());
    }

    @GetMapping("/oauth2/authorize/{provider}")
    public ResponseEntity<OAuthUrlResponse> getOAuthAuthorizeUrl(@PathVariable String provider) {
        if (oauthService == null) {
            return ResponseEntity.badRequest().body(new OAuthUrlResponse(
                    false,
                    provider,
                    null,
                    "OAuth service is not configured on this server."
            ));
        }
        OAuthUrlResponse response = oauthService.getAuthorizationUrl(provider);
        if (!response.isConfigured()) {
            return ResponseEntity.badRequest().body(response);
        }
        return ResponseEntity.ok(response);
    }

    @PostMapping("/oauth2/exchange/{provider}")
    public ResponseEntity<AuthResponse> exchangeOAuthCode(
            @PathVariable String provider,
            @Valid @RequestBody OAuthExchangeRequest request) {
        if (oauthService == null) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        }
        AuthResponse response = oauthService.exchangeCode(provider, request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/oauth2/exchange")
    public ResponseEntity<AuthResponse> exchangeOAuthCodeGeneric(
            @Valid @RequestBody OAuthExchangeRequest request) {
        if (oauthService == null) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        }
        AuthResponse response = oauthService.exchangeCode(request.getProvider(), request);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/oauth2/callback/{provider}")
    public RedirectView handleOAuthCallback(
            @PathVariable String provider,
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String error) {
        if (oauthService == null) {
            RedirectView redirectView = new RedirectView();
            redirectView.setUrl("/auth/callback?error=OAuth+service+is+not+active+on+this+server");
            return redirectView;
        }
        String redirectUrl = oauthService.handleCallback(provider, code, state, error);
        RedirectView redirectView = new RedirectView();
        redirectView.setUrl(redirectUrl);
        return redirectView;
    }
}
