package com.careeriq.security;

import com.careeriq.application.repository.ApplicationRepository;
import com.careeriq.interview.repository.QuizAttemptRepository;
import com.careeriq.interview.repository.UserSubsectionProgressRepository;
import com.careeriq.interview.service.InterviewCurriculumService;
import com.careeriq.job.repository.JobMatchAnalysisRepository;
import com.careeriq.job.repository.SavedJobRepository;
import com.careeriq.resume.repository.ResumeRepository;
import com.careeriq.security.dto.*;
import com.careeriq.user.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final UserPreferencesRepository userPreferencesRepository;
    private final ResumeRepository resumeRepository;
    private final SavedJobRepository savedJobRepository;
    private final ApplicationRepository applicationRepository;
    private final JobMatchAnalysisRepository matchAnalysisRepository;
    private final UserSubsectionProgressRepository subsectionProgressRepository;
    private final QuizAttemptRepository quizAttemptRepository;
    private final InterviewCurriculumService curriculumService;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider tokenProvider;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private org.springframework.core.env.Environment env;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.careeriq.security.service.EmailService emailService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private OtpProperties otpProperties = new OtpProperties();

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       JwtTokenProvider tokenProvider) {
        this(userRepository, null, null, null, null, null, null, null, null, null, passwordEncoder, authenticationManager, tokenProvider);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public AuthService(UserRepository userRepository,
                       UserProfileRepository userProfileRepository,
                       UserPreferencesRepository userPreferencesRepository,
                       ResumeRepository resumeRepository,
                       SavedJobRepository savedJobRepository,
                       ApplicationRepository applicationRepository,
                       JobMatchAnalysisRepository matchAnalysisRepository,
                       UserSubsectionProgressRepository subsectionProgressRepository,
                       QuizAttemptRepository quizAttemptRepository,
                       InterviewCurriculumService curriculumService,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       JwtTokenProvider tokenProvider) {
        this.userRepository = userRepository;
        this.userProfileRepository = userProfileRepository;
        this.userPreferencesRepository = userPreferencesRepository;
        this.resumeRepository = resumeRepository;
        this.savedJobRepository = savedJobRepository;
        this.applicationRepository = applicationRepository;
        this.matchAnalysisRepository = matchAnalysisRepository;
        this.subsectionProgressRepository = subsectionProgressRepository;
        this.quizAttemptRepository = quizAttemptRepository;
        this.curriculumService = curriculumService;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.tokenProvider = tokenProvider;
    }

    public void setEmailService(com.careeriq.security.service.EmailService emailService) {
        this.emailService = emailService;
    }

    public void setOtpProperties(OtpProperties otpProperties) {
        this.otpProperties = otpProperties != null ? otpProperties : new OtpProperties();
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = request.getEmail().toLowerCase().trim();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new IllegalArgumentException("Email is already registered: " + request.getEmail());
        }

        String mobile = (request.getMobileNumber() != null && !request.getMobileNumber().isBlank())
                ? request.getMobileNumber().trim()
                : null;

        if (mobile != null && userRepository.existsByMobileNumber(mobile)) {
            throw new IllegalArgumentException("Mobile number is already registered: " + mobile);
        }

        if (request.getConfirmPassword() != null && !request.getConfirmPassword().isBlank()) {
            if (!request.getPassword().equals(request.getConfirmPassword())) {
                throw new IllegalArgumentException("Passwords do not match");
            }
        }

        User user = new User(
            email,
            request.getFullName().trim(),
            mobile,
            passwordEncoder.encode(request.getPassword()),
            "USER"
        );
        user = userRepository.save(user);

        UserPrincipal principal = UserPrincipal.create(user);
        String token = tokenProvider.generateToken(principal);

        return new AuthResponse(token, toDto(user));
    }

    public AuthResponse login(LoginRequest request) {
        String identifier = request.getResolvedIdentifier();
        if (identifier.isBlank()) {
            throw new BadCredentialsException("Email or mobile number is required");
        }

        Authentication authentication = authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(
                identifier,
                request.getPassword()
            )
        );

        SecurityContextHolder.getContext().setAuthentication(authentication);
        UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
        String token = tokenProvider.generateToken(principal);

        User user = userRepository.findById(principal.getId()).orElse(null);
        return new AuthResponse(token, user != null ? toDto(user) : new UserDto(principal.getId(), principal.getUsername(), principal.getFullName(), principal.getMobileNumber(), "USER"));
    }

    @Transactional(readOnly = true)
    public UserDto getCurrentUser(UserPrincipal principal) {
        if (principal == null) {
            return null;
        }
        User user = userRepository.findById(principal.getId()).orElse(null);
        if (user == null) return null;
        return toDto(user);
    }

    @Transactional(readOnly = true)
    public User getCurrentUserEntity() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal principal) {
            return userRepository.findById(principal.getId()).orElse(null);
        }
        return null;
    }

    @Transactional(readOnly = true)
    public User getRequiredCurrentUserEntity() {
        User user = getCurrentUserEntity();
        if (user == null) {
            throw new BadCredentialsException("Authentication required");
        }
        return user;
    }

    @Transactional
    public UserDto updateProfile(UserPrincipal principal, ProfileUpdateRequest request) {
        if (principal == null) {
            throw new BadCredentialsException("Authentication required to update profile");
        }

        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        String newEmail = request.getEmail().toLowerCase().trim();
        if (!user.getEmail().equalsIgnoreCase(newEmail)) {
            if (userRepository.existsByEmailIgnoreCase(newEmail)) {
                throw new IllegalArgumentException("Email is already registered by another account");
            }
            user.setEmail(newEmail);
        }

        String newMobile = (request.getMobileNumber() != null && !request.getMobileNumber().isBlank())
                ? request.getMobileNumber().trim()
                : null;

        if (newMobile != null && !newMobile.equals(user.getMobileNumber())) {
            if (userRepository.existsByMobileNumber(newMobile)) {
                throw new IllegalArgumentException("Mobile number is already registered by another account");
            }
            user.setMobileNumber(newMobile);
        } else if (newMobile == null) {
            user.setMobileNumber(null);
        }

        user.setFullName(request.getFullName().trim());
        user = userRepository.save(user);

        return toDto(user);
    }

    @Transactional
    public Map<String, String> changePassword(UserPrincipal principal, ChangePasswordRequest request) {
        if (principal == null) {
            throw new BadCredentialsException("Authentication required to change password");
        }

        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            throw new BadCredentialsException("Current password is incorrect");
        }

        if (request.getConfirmPassword() != null && !request.getConfirmPassword().isBlank()) {
            if (!request.getNewPassword().equals(request.getConfirmPassword())) {
                throw new IllegalArgumentException("New password and confirmation do not match");
            }
        }

        if (passwordEncoder.matches(request.getNewPassword(), user.getPassword())) {
            throw new IllegalArgumentException("New password cannot be the same as the current password");
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        user.setUpdatedAt(OffsetDateTime.now());
        userRepository.saveAndFlush(user);

        return Map.of("message", "Password changed successfully");
    }

    @Transactional
    public Map<String, Object> requestPasswordResetOtp(ForgotPasswordRequest request) {
        String identifier = request.getIdentifier() != null ? request.getIdentifier().trim() : "";
        if (identifier.isBlank()) {
            throw new IllegalArgumentException("Email address or registered mobile number is required.");
        }

        OtpProperties props = otpProperties != null ? otpProperties : new OtpProperties();
        boolean emailConfigured = emailService != null && emailService.isConfigured();

        // If email service is not configured on the host, fail gracefully with clear delivery status
        // while preserving generic messaging to defend against account enumeration
        if (!emailConfigured) {
            log.warn("[AUTH_OTP_BLOCKED] Password reset OTP requested, but email delivery service is not configured (RESEND_API_KEY / email provider credentials unset).");
            return Map.of(
                    "status", "DELIVERY_FAILED",
                    "deliveryMethod", "UNAVAILABLE",
                    "message", "Email verification service is not configured on this server. Please configure RESEND_API_KEY (or email credentials) or contact support.",
                    "cooldownSeconds", 0L,
                    "expirationMinutes", props.getExpirationMinutes()
            );
        }

        User user = userRepository.findByIdentifier(identifier).orElse(null);

        if (user != null) {
            // Check resend cooldown
            int cooldownSeconds = props.getResendCooldownSeconds();
            if (user.getOtpLastSentAt() != null) {
                long elapsedSeconds = java.time.Duration.between(user.getOtpLastSentAt(), OffsetDateTime.now()).toSeconds();
                if (elapsedSeconds < cooldownSeconds) {
                    long remaining = cooldownSeconds - elapsedSeconds;
                    return Map.of(
                            "status", "COOLDOWN",
                            "message", "Please wait " + remaining + " seconds before requesting a new verification code.",
                            "cooldownSeconds", remaining
                    );
                }
            }

            boolean isMobile = !identifier.contains("@") && identifier.matches("^[+0-9\\s\\-\\(\\)]{7,25}$");
            if (isMobile && (user.getEmail() == null || user.getEmail().isBlank())) {
                return Map.of(
                        "status", "UNSUPPORTED",
                        "message", "SMS recovery is currently unavailable because SMS delivery is not configured on this server. Please use your registered email address."
                );
            }

            // Generate secure 6-digit numeric OTP (Never log or store in plaintext!)
            java.security.SecureRandom random = new java.security.SecureRandom();
            int code = 100000 + random.nextInt(900000);
            String otp = String.valueOf(code);

            // Attempt delivery via configured email service
            boolean dispatched = emailService.sendPasswordResetOtp(user.getEmail(), user.getFullName(), otp, props.getExpirationMinutes());
            if (!dispatched) {
                log.error("[AUTH_OTP_DISPATCH_FAILED] Email provider reported delivery failure for password reset OTP.");
                return Map.of(
                        "status", "DELIVERY_FAILED",
                        "deliveryMethod", "EMAIL",
                        "message", "Unable to dispatch verification email at this time. Please verify service configuration or try again later.",
                        "cooldownSeconds", 0L,
                        "expirationMinutes", props.getExpirationMinutes()
                );
            }

            // Store BCrypt hash of OTP only after verified dispatch
            user.setOtpHash(passwordEncoder.encode(otp));
            user.setOtpExpiry(OffsetDateTime.now().plusMinutes(props.getExpirationMinutes()));
            user.setOtpAttempts(0);
            user.setOtpLastSentAt(OffsetDateTime.now());
            userRepository.saveAndFlush(user);

            String maskedEmail = maskEmail(user.getEmail());
            String deliveryMethod = isMobile ? "EMAIL_FALLBACK" : "EMAIL";
            String message = isMobile
                    ? "SMS service is not configured on this server. A verification code has been dispatched to your registered email (" + maskedEmail + ")."
                    : "A 6-digit verification code has been dispatched to " + maskedEmail + ".";

            return Map.of(
                    "status", "SENT",
                    "deliveryMethod", deliveryMethod,
                    "destination", maskedEmail,
                    "cooldownSeconds", (long) cooldownSeconds,
                    "expirationMinutes", props.getExpirationMinutes(),
                    "message", message
            );
        }

        // Never reveal whether an account exists through the recovery response
        return Map.of(
                "status", "SENT",
                "deliveryMethod", "EMAIL",
                "destination", maskIdentifier(identifier),
                "cooldownSeconds", (long) props.getResendCooldownSeconds(),
                "expirationMinutes", props.getExpirationMinutes(),
                "message", "If an account with this identifier exists, a 6-digit verification code has been dispatched."
        );
    }

    @Transactional
    public Map<String, Object> verifyOtp(OtpVerificationRequest request) {
        String identifier = request.getIdentifier() != null ? request.getIdentifier().trim() : "";
        String otp = request.getOtp() != null ? request.getOtp().trim() : "";

        if (identifier.isBlank() || otp.isBlank()) {
            throw new IllegalArgumentException("Identifier and verification code are required.");
        }

        User user = userRepository.findByIdentifier(identifier)
                .orElseThrow(() -> new BadCredentialsException("Invalid verification code or identifier."));

        if (user.getOtpHash() == null || user.getOtpExpiry() == null) {
            throw new IllegalArgumentException("No active verification code found. Please request a new code.");
        }

        if (OffsetDateTime.now().isAfter(user.getOtpExpiry())) {
            user.setOtpHash(null);
            user.setOtpExpiry(null);
            userRepository.saveAndFlush(user);
            throw new IllegalArgumentException("Verification code has expired. Please request a new code.");
        }

        OtpProperties props = otpProperties != null ? otpProperties : new OtpProperties();
        int attempts = user.getOtpAttempts() != null ? user.getOtpAttempts() : 0;
        int maxAttempts = props.getMaxAttempts();

        if (attempts >= maxAttempts) {
            user.setOtpHash(null);
            user.setOtpExpiry(null);
            userRepository.saveAndFlush(user);
            throw new IllegalArgumentException("Maximum verification attempts exceeded. Code has been invalidated. Please request a new code.");
        }

        if (!passwordEncoder.matches(otp, user.getOtpHash())) {
            user.setOtpAttempts(attempts + 1);
            userRepository.saveAndFlush(user);
            int remaining = maxAttempts - (attempts + 1);
            if (remaining <= 0) {
                user.setOtpHash(null);
                user.setOtpExpiry(null);
                userRepository.saveAndFlush(user);
                throw new BadCredentialsException("Invalid verification code. Maximum attempts exceeded; code has been invalidated.");
            }
            throw new BadCredentialsException("Invalid verification code. " + remaining + " attempts remaining.");
        }

        // OTP verified successfully: issue single-use reset session token valid for 15 minutes
        String resetToken = UUID.randomUUID().toString();
        user.setResetPasswordToken(resetToken);
        user.setResetTokenExpiry(OffsetDateTime.now().plusMinutes(15));
        user.setOtpHash(null); // Consumed immediately
        user.setOtpExpiry(null);
        user.setOtpAttempts(0);
        user.setUpdatedAt(OffsetDateTime.now());
        userRepository.saveAndFlush(user);

        return Map.of(
                "valid", true,
                "resetToken", resetToken,
                "message", "Verification code confirmed successfully. Please set your new password."
        );
    }

    @Transactional
    public Map<String, String> resetPasswordWithOtp(OtpResetPasswordRequest request) {
        String token = request.getResetToken() != null ? request.getResetToken().trim() : "";
        if (token.isBlank() && request.getToken() != null) {
            token = request.getToken().trim();
        }
        if (token.isBlank()) {
            throw new IllegalArgumentException("Reset session token is missing.");
        }

        String newPassword = request.getNewPassword();
        if (newPassword == null || newPassword.isBlank()) {
            newPassword = request.getPassword();
        }
        if (newPassword == null || newPassword.length() < 6) {
            throw new IllegalArgumentException("New password must be at least 6 characters.");
        }

        String confirmPassword = request.getConfirmPassword();
        if (confirmPassword == null || !newPassword.equals(confirmPassword)) {
            throw new IllegalArgumentException("New password and confirmation do not match.");
        }

        User user = userRepository.findByResetPasswordToken(token)
                .orElseThrow(() -> new IllegalArgumentException("Invalid or expired password reset session. Please request a new code."));

        if (user.getResetTokenExpiry() == null || OffsetDateTime.now().isAfter(user.getResetTokenExpiry())) {
            throw new IllegalArgumentException("Password reset session has expired. Please start over.");
        }

        if (passwordEncoder.matches(newPassword, user.getPassword())) {
            throw new IllegalArgumentException("New password cannot be the same as your current password.");
        }

        String encodedPassword = passwordEncoder.encode(newPassword);
        OffsetDateTime now = OffsetDateTime.now();

        // 1. Direct atomic DB update via @Modifying query for guaranteed database persistence
        int updatedRows = userRepository.updatePasswordAndClearResetToken(
                user.getId(),
                encodedPassword,
                now
        );

        if (updatedRows != 1) {
            throw new IllegalStateException("Database failed to update password for user account. Expected 1 row updated, but was " + updatedRows + ".");
        }

        // 2. Reload the user from database to verify persisted state
        User reloadedUser = userRepository.findById(user.getId())
                .orElseThrow(() -> new IllegalStateException("User account not found after password update."));

        // 3. Verify the new password with passwordEncoder.matches()
        if (!passwordEncoder.matches(newPassword, reloadedUser.getPassword())) {
            throw new IllegalStateException("Verification check failed: updated password hash was not persisted.");
        }

        log.info("[AUTH_PASSWORD_RESET_SUCCESS] Successfully updated password for user id: {}", user.getId());

        return Map.of("message", "Password has been successfully reset. You may now sign in.");
    }

    @Transactional
    public Map<String, String> forgotPassword(ForgotPasswordRequest request) {
        Map<String, Object> otpRes = requestPasswordResetOtp(request);
        return Map.of(
                "status", String.valueOf(otpRes.getOrDefault("status", "SENT")),
                "message", String.valueOf(otpRes.getOrDefault("message", "Instructions sent."))
        );
    }

    @Transactional
    public Map<String, String> resetPassword(ResetPasswordRequest request) {
        return resetPasswordWithOtp(new OtpResetPasswordRequest(
                request.getToken(),
                request.getNewPassword(),
                request.getConfirmPassword()
        ));
    }

    public static String maskEmail(String email) {
        if (email == null || !email.contains("@")) return "registered email";
        String[] parts = email.split("@", 2);
        String name = parts[0];
        String domain = parts[1];
        if (name.length() <= 2) {
            return name.charAt(0) + "***@" + domain;
        }
        return name.substring(0, 2) + "***" + name.charAt(name.length() - 1) + "@" + domain;
    }

    public static String maskIdentifier(String id) {
        if (id == null || id.isBlank()) return "registered account";
        if (id.contains("@")) return maskEmail(id);
        String digits = id.replaceAll("\\s+", "");
        if (digits.length() <= 4) return "****";
        return digits.substring(0, 2) + "****" + digits.substring(digits.length() - 2);
    }

    @Transactional(readOnly = true)
    public UserProfileFullDto getFullProfile(UserPrincipal principal) {
        if (principal == null) {
            throw new BadCredentialsException("Authentication required");
        }
        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        UserProfile profile = userProfileRepository.findByUserId(user.getId()).orElse(null);

        long resumesCount = resumeRepository.countByUserId(user.getId());
        long savedJobsCount = savedJobRepository.countByUserId(user.getId());
        long applicationsCount = applicationRepository.countByUserId(user.getId());
        long matchAnalysesCount = matchAnalysisRepository.countByUserId(user.getId());
        long completedSubsections = subsectionProgressRepository.countCompletedSubsectionsForUser(user.getId());
        long totalQuizzes = quizAttemptRepository.countByUserId(user.getId());

        int totalSubsections = curriculumService.getTotalSubsectionsCount();
        int progressPct = totalSubsections > 0 ? (int) ((completedSubsections * 100) / totalSubsections) : 0;

        Double avgScore = quizAttemptRepository.getAverageScoreForUser(user.getId());
        Integer bestScore = quizAttemptRepository.getBestScoreForUser(user.getId());

        return new UserProfileFullDto(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getMobileNumber(),
                user.getRole(),
                user.getCreatedAt(),
                profile != null ? profile.getHeadline() : null,
                profile != null ? profile.getBio() : null,
                profile != null ? profile.getCurrentJobRole() : null,
                profile != null ? profile.getTargetRole() : null,
                profile != null ? profile.getYearsOfExperience() : 0,
                profile != null ? profile.getSkills() : null,
                profile != null ? profile.getLinkedinUrl() : null,
                profile != null ? profile.getGithubUrl() : null,
                profile != null ? profile.getPortfolioUrl() : null,
                profile != null ? profile.getWebsiteUrl() : null,
                resumesCount,
                savedJobsCount,
                applicationsCount,
                matchAnalysesCount,
                completedSubsections,
                totalQuizzes,
                progressPct,
                avgScore != null ? avgScore.intValue() : 0,
                bestScore != null ? bestScore : 0
        );
    }

    @Transactional
    public UserProfileFullDto updateFullProfile(UserPrincipal principal, UserProfileUpdateRequest request) {
        if (principal == null) {
            throw new BadCredentialsException("Authentication required");
        }
        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        if (request.fullName() != null && !request.fullName().isBlank()) {
            user.setFullName(request.fullName().trim());
        }
        if (request.mobileNumber() != null) {
            user.setMobileNumber(request.mobileNumber().isBlank() ? null : request.mobileNumber().trim());
        }
        userRepository.save(user);

        UserProfile profile = userProfileRepository.findByUserId(user.getId())
                .orElseGet(() -> {
                    UserProfile p = new UserProfile();
                    p.setUser(user);
                    return p;
                });

        if (request.headline() != null) profile.setHeadline(request.headline().trim());
        if (request.bio() != null) profile.setBio(request.bio().trim());
        if (request.currentJobRole() != null) profile.setCurrentJobRole(request.currentJobRole().trim());
        if (request.targetRole() != null) profile.setTargetRole(request.targetRole().trim());
        if (request.yearsOfExperience() != null) profile.setYearsOfExperience(request.yearsOfExperience());
        if (request.skills() != null) profile.setSkills(request.skills().trim());
        if (request.linkedinUrl() != null) profile.setLinkedinUrl(request.linkedinUrl().trim());
        if (request.githubUrl() != null) profile.setGithubUrl(request.githubUrl().trim());
        if (request.portfolioUrl() != null) profile.setPortfolioUrl(request.portfolioUrl().trim());
        if (request.websiteUrl() != null) profile.setWebsiteUrl(request.websiteUrl().trim());

        userProfileRepository.save(profile);
        return getFullProfile(principal);
    }

    @Transactional(readOnly = true)
    public UserPreferencesDto getPreferences(UserPrincipal principal) {
        if (principal == null) {
            return new UserPreferencesDto("DARK", "PURPLE", "MEDIUM", false, false, false);
        }
        UserPreferences prefs = userPreferencesRepository.findByUserId(principal.getId()).orElse(null);
        if (prefs == null) {
            return new UserPreferencesDto("DARK", "PURPLE", "MEDIUM", false, false, false);
        }
        return new UserPreferencesDto(
                prefs.getTheme(),
                prefs.getAccentColor(),
                prefs.getFontSize(),
                prefs.getSidebarCollapsed(),
                prefs.getReducedMotion(),
                prefs.getHighContrast()
        );
    }

    @Transactional
    public UserPreferencesDto updatePreferences(UserPrincipal principal, UserPreferencesDto dto) {
        if (principal == null) {
            throw new BadCredentialsException("Authentication required");
        }
        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        UserPreferences prefs = userPreferencesRepository.findByUserId(user.getId())
                .orElseGet(() -> new UserPreferences(user));

        if (dto.theme() != null) prefs.setTheme(dto.theme());
        if (dto.accentColor() != null) prefs.setAccentColor(dto.accentColor());
        if (dto.fontSize() != null) prefs.setFontSize(dto.fontSize());
        prefs.setSidebarCollapsed(dto.sidebarCollapsed());
        prefs.setReducedMotion(dto.reducedMotion());
        prefs.setHighContrast(dto.highContrast());

        prefs = userPreferencesRepository.save(prefs);
        return new UserPreferencesDto(
                prefs.getTheme(),
                prefs.getAccentColor(),
                prefs.getFontSize(),
                prefs.getSidebarCollapsed(),
                prefs.getReducedMotion(),
                prefs.getHighContrast()
        );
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
}
