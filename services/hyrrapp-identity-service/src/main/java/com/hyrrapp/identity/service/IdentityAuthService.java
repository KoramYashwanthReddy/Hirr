package com.hyrrapp.identity.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.common.communication.InternalServiceProperties;
import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.identity.dto.*;
import com.hyrrapp.identity.entity.IdentityPasswordResetToken;
import com.hyrrapp.identity.entity.IdentityUser;
import com.hyrrapp.identity.entity.Role;
import com.hyrrapp.identity.repository.IdentityPasswordResetTokenRepository;
import com.hyrrapp.identity.repository.IdentityUserRepository;
import com.hyrrapp.identity.security.IdentityJwtTokenProvider;
import com.hyrrapp.identity.security.IdentityUserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import java.net.URI;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import jakarta.annotation.PostConstruct;

@Slf4j
@Service
@RequiredArgsConstructor
public class IdentityAuthService {

    private final IdentityUserRepository userRepository;
    private final IdentityAuditRecorder auditRecorder;
    private final IdentityPasswordResetTokenRepository passwordResetTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final IdentityJwtTokenProvider tokenProvider;
    private final IdentityRefreshTokenService refreshTokenService;
    private final IdentityOtpService otpService;
    private final JavaMailSender mailSender;
    private final InternalServiceProperties internalServiceProperties;

    private static final SecureRandom RESET_TOKEN_RANDOM = new SecureRandom();

    @Value("${hyrrapp.auth.password-reset-url:http://localhost:8084/auth/reset-password/}")
    private String passwordResetUrl;

    @Autowired
    private Environment environment;

    @Value("${hyrrapp.auth.mail-from:${spring.mail.username:noreply@hyrrapp.com}}")
    private String mailFrom;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.identity.client.ProfileProvisioningClient profileProvisioningClient;

    @PostConstruct
    void validatePasswordResetUrl() {
        boolean production = Arrays.stream(environment.getActiveProfiles())
                .anyMatch(profile -> "prod".equalsIgnoreCase(profile) || "production".equalsIgnoreCase(profile));
        if (!production) return;

        try {
            URI resetUri = URI.create(passwordResetUrl.trim()).normalize();
            String host = resetUri.getHost();
            String path = resetUri.getPath();
            String normalizedHost = host == null ? "" : host.toLowerCase(Locale.ROOT);
            boolean ipLiteral = normalizedHost.contains(":")
                    || normalizedHost.matches("\\d{1,3}(\\.\\d{1,3}){3}");
            boolean localHost = ipLiteral || !normalizedHost.contains(".")
                    || normalizedHost.equals("localhost") || normalizedHost.endsWith(".localhost")
                    || normalizedHost.endsWith(".local") || normalizedHost.endsWith(".internal")
                    || normalizedHost.endsWith(".test") || normalizedHost.endsWith(".example")
                    || normalizedHost.endsWith(".invalid");
            boolean resetPage = path != null && (path.endsWith("/auth/reset-password")
                    || path.endsWith("/auth/reset-password/")) && !path.contains("..");
            if (!"https".equalsIgnoreCase(resetUri.getScheme()) || localHost
                    || resetUri.getUserInfo() != null || resetUri.getQuery() != null
                    || resetUri.getFragment() != null || !resetUri.isAbsolute()
                    || resetUri.isOpaque() || !resetPage) {
                throw new IllegalStateException("Production password reset URL must be a public HTTPS reset-password page URL without credentials, query, or fragment.");
            }
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("Production password reset URL must be a valid public HTTPS URL.", ex);
        }
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase(java.util.Locale.ROOT);

        if (!otpService.isEmailVerificationTokenValid(normalizedEmail, request.getEmailVerificationToken())) {
            throw new BadRequestException("Email verification is required. Request and verify a new code before registering.");
        }

        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new DuplicateResourceException("User with email '" + normalizedEmail + "' already exists");
        }

        String fName = request.getFirstName() != null && !request.getFirstName().isBlank()
                ? request.getFirstName().trim()
                : (normalizedEmail.contains("@") ? normalizedEmail.substring(0, normalizedEmail.indexOf('@')) : normalizedEmail);

        String lName = request.getLastName() != null ? request.getLastName().trim() : "";
        String fullName = request.getName() != null && !request.getName().isBlank()
                ? request.getName().trim()
                : (fName + " " + lName).trim();

        IdentityUser user = IdentityUser.builder()
                .name(fullName)
                .firstName(fName)
                .lastName(lName)
                .email(normalizedEmail)
                .password(passwordEncoder.encode(request.getPassword()))
                .role(Role.USER) // Strict requirement: Always default to USER
                .active(true)
                .status("ACTIVE")
                .twoFactorEnabled(false)
                .build();

        IdentityUser savedUser = userRepository.save(user);
        log.info("Identity Service: Registered new user ID: {} email: {}", savedUser.getId(), savedUser.getEmail());

        if (profileProvisioningClient != null) {
            profileProvisioningClient.provisionCandidateProfile(
                    savedUser.getId(), savedUser.getFirstName(), savedUser.getLastName(), savedUser.getEmail());
        }

        recordAudit("USER_REGISTERED", normalizedEmail, "SUCCESS", "User account registered", null);

        return UserResponse.fromEntity(savedUser);
    }

    @Transactional
    public AuthResponse login(LoginRequest request, HttpServletRequest httpRequest) {
        String identifier = request.getEmail().trim().toLowerCase(java.util.Locale.ROOT);

        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(identifier, request.getPassword())
            );
        } catch (BadCredentialsException ex) {
            recordAudit("AUTHENTICATION_FAILED", identifier, "FAILURE", "Invalid credentials", getClientIp(httpRequest));
            throw new BadCredentialsException("Invalid username or password");
        } catch (Exception ex) {
            recordAudit("AUTHENTICATION_FAILED", identifier, "FAILURE",
                    "Authentication processing failed (" + ex.getClass().getSimpleName() + ")", getClientIp(httpRequest));
            throw ex;
        }

        IdentityUserPrincipal userPrincipal = (IdentityUserPrincipal) authentication.getPrincipal();
        IdentityUser user = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userPrincipal.getId()));

        if (passwordEncoder.upgradeEncoding(user.getPassword())) {
            user.setPassword(passwordEncoder.encode(request.getPassword()));
            userRepository.save(user);
            log.info("Upgraded password hash for identity user id {}", user.getId());
        }

        if (!user.isEnabled()) {
            recordAudit("AUTHENTICATION_BLOCKED", identifier, "FAILURE", "Account disabled or expired", getClientIp(httpRequest));
            throw new UnauthorizedException("User account is disabled or expired");
        }

        if (user.isTwoFactorEnabled()) {
            IdentityOtpService.LoginChallenge challenge = otpService.issueLoginChallenge(user);
            recordAudit("2FA_INITIATED", identifier, "SUCCESS", "2FA challenge required", getClientIp(httpRequest));
            return AuthResponse.twoFactorRequired(challenge.tempToken(), challenge.maskedEmail());
        }

        SecurityContextHolder.getContext().setAuthentication(authentication);

        IdentityRefreshTokenService.IssuedRefreshCredential refreshCredential =
                refreshTokenService.createRefreshCredential(user, httpRequest);
        String token = tokenProvider.generateTokenFromUserDetails(userPrincipal, refreshCredential.sessionId());

        recordAudit("AUTHENTICATION_SUCCESS", identifier, "SUCCESS", "User authenticated successfully", getClientIp(httpRequest));

        return AuthResponse.of(token, refreshCredential.rawToken(), tokenProvider.getExpirationMs(), UserResponse.fromEntity(user));
    }

    @Transactional(noRollbackFor = BadRequestException.class)
    public AuthResponse verifyTwoFactor(String tempToken, String code, HttpServletRequest httpRequest) {
        IdentityUser user = otpService.verifyLoginChallenge(tempToken, code);
        IdentityUserPrincipal principal = IdentityUserPrincipal.create(user);
        IdentityRefreshTokenService.IssuedRefreshCredential refreshCredential =
                refreshTokenService.createRefreshCredential(user, httpRequest);
        String accessToken = tokenProvider.generateTokenFromUserDetails(principal, refreshCredential.sessionId());
        recordAudit("AUTHENTICATION_2FA_SUCCESS", user.getEmail(), "SUCCESS",
                "Second factor verified", getClientIp(httpRequest));
        return AuthResponse.of(accessToken, refreshCredential.rawToken(), tokenProvider.getExpirationMs(), UserResponse.fromEntity(user));
    }

    public void resendTwoFactor(String tempToken) {
        otpService.resendLoginChallenge(tempToken);
    }

    private String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    @Transactional(readOnly = true)
    public TwoFactorStatusResponse getTwoFactorStatus(String email) {
        IdentityUser user = userRepository.findByEmail(normalize(email))
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
        requireTwoFactorManageable(user);
        return twoFactorStatus(user);
    }

    @Transactional
    public TwoFactorStatusResponse enableTwoFactor(String email, String currentPassword, HttpServletRequest request) {
        IdentityUser user = findTwoFactorUserForUpdate(email);
        requireTwoFactorManageable(user);
        verifyCurrentPassword(user, currentPassword);
        if (user.isTwoFactorEnabled()) {
            throw new BadRequestException("Two-factor authentication is already enabled.");
        }
        otpService.sendTwoFactorEnrollmentCode(user);
        return twoFactorStatus(user);
    }

    @Transactional(noRollbackFor = BadRequestException.class)
    public TwoFactorStatusResponse confirmEnableTwoFactor(String email, String code, HttpServletRequest request) {
        IdentityUser user = findTwoFactorUserForUpdate(email);
        requireTwoFactorManageable(user);
        if (user.isTwoFactorEnabled()) {
            throw new BadRequestException("Two-factor authentication is already enabled.");
        }
        otpService.verifyTwoFactorEnrollmentCode(user, code);
        user.setTwoFactorEnabled(true);
        invalidateSessionsAfterTwoFactorChange(user, "TWO_FACTOR_ENABLED");
        userRepository.save(user);
        recordAudit("TWO_FACTOR_ENABLED", user.getEmail(), "SUCCESS",
                "Two-factor authentication enabled; existing sessions revoked", getClientIp(request));
        return twoFactorStatus(user);
    }

    @Transactional
    public TwoFactorStatusResponse beginDisableTwoFactor(String email, String currentPassword, HttpServletRequest request) {
        IdentityUser user = findTwoFactorUserForUpdate(email);
        requireTwoFactorManageable(user);
        if (!user.isTwoFactorEnabled()) {
            throw new BadRequestException("Two-factor authentication is already disabled.");
        }
        verifyCurrentPassword(user, currentPassword);
        otpService.sendTwoFactorDisableCode(user);
        return twoFactorStatus(user);
    }

    @Transactional(noRollbackFor = BadRequestException.class)
    public TwoFactorStatusResponse confirmDisableTwoFactor(String email, String code, HttpServletRequest request) {
        IdentityUser user = findTwoFactorUserForUpdate(email);
        requireTwoFactorManageable(user);
        if (!user.isTwoFactorEnabled()) {
            throw new BadRequestException("Two-factor authentication is already disabled.");
        }
        otpService.verifyTwoFactorDisableCode(user, code);
        user.setTwoFactorEnabled(false);
        invalidateSessionsAfterTwoFactorChange(user, "TWO_FACTOR_DISABLED");
        userRepository.save(user);
        recordAudit("TWO_FACTOR_DISABLED", user.getEmail(), "SUCCESS",
                "Two-factor authentication disabled; existing sessions revoked", getClientIp(request));
        return twoFactorStatus(user);
    }

    private IdentityUser findTwoFactorUserForUpdate(String email) {
        String normalizedEmail = normalize(email);
        return userRepository.findByEmailForUpdate(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", normalizedEmail));
    }

    private void requireTwoFactorManageable(IdentityUser user) {
        if (!user.isEnabled()) {
            throw new UnauthorizedException("Two-factor settings are unavailable for this account.");
        }
    }

    private void verifyCurrentPassword(IdentityUser user, String currentPassword) {
        if (currentPassword == null || currentPassword.isBlank() || user.getPassword() == null
                || !passwordEncoder.matches(currentPassword, user.getPassword())) {
            throw new BadRequestException("Current password is incorrect.");
        }
    }

    private void invalidateSessionsAfterTwoFactorChange(IdentityUser user, String reason) {
        user.setCredentialVersion(user.getCredentialVersion() + 1);
        refreshTokenService.revokeAllUserTokens(user.getId(), reason);
    }

    private TwoFactorStatusResponse twoFactorStatus(IdentityUser user) {
        return TwoFactorStatusResponse.builder()
                .twoFactorEnabled(user.isTwoFactorEnabled())
                .maskedEmail(maskEmail(user.getEmail()))
                .build();
    }

    public OtpResponse sendEmailVerificationCode(String email) {
        return otpService.sendEmailVerificationCode(email);
    }

    public OtpResponse verifyEmailCode(String email, String code) {
        return otpService.verifyEmailCode(email, code);
    }

    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(String email) {
        String normalizedEmail = email.trim().toLowerCase(java.util.Locale.ROOT);
        IdentityUser user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", normalizedEmail));

        return UserResponse.fromEntity(user);
    }

    @Transactional(readOnly = true)
    public UserResponse getUserById(Long id) {
        IdentityUser user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));

        return UserResponse.fromEntity(user);
    }

    @Transactional
    public ForgotPasswordResponse forgotPassword(ForgotPasswordRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase(java.util.Locale.ROOT);
        Optional<IdentityUser> userOpt = userRepository.findByEmail(normalizedEmail);
        passwordResetTokenRepository.deleteExpiredOrConsumedBefore(Instant.now().minus(30, ChronoUnit.DAYS));
        if (userOpt.isPresent()) {
            IdentityUser user = userRepository.findByEmailForUpdate(normalizedEmail).orElseThrow();
            if (passwordResetTokenRepository.existsByUserIdAndCreatedAtAfter(user.getId(), Instant.now().minus(60, ChronoUnit.SECONDS))) {
                return ForgotPasswordResponse.builder()
                        .message("If an account exists for this email address, password reset instructions will be sent.")
                        .build();
            }
            byte[] randomBytes = new byte[32];
            RESET_TOKEN_RANDOM.nextBytes(randomBytes);
            String token = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
            passwordResetTokenRepository.deleteOutstandingForUser(user.getId());
            IdentityPasswordResetToken resetToken = new IdentityPasswordResetToken();
            resetToken.setUser(user);
            resetToken.setTokenHash(hashResetToken(token));
            resetToken.setExpiresAt(Instant.now().plus(15, ChronoUnit.MINUTES));
            passwordResetTokenRepository.save(resetToken);

            String separator = passwordResetUrl.contains("#") ? "&" : "#";
            String resetLink = passwordResetUrl + separator + "token=" + token;
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(mailFrom);
            message.setTo(user.getEmail());
            message.setSubject("Password reset request");
            message.setText("We received a request to reset your password. Use this one-time link within 15 minutes:\n\n"
                    + resetLink + "\n\nIf you did not request this, ignore this message.");
            try {
                mailSender.send(message);
                recordAudit("PASSWORD_RESET_REQUESTED", normalizedEmail, "SUCCESS", "Reset instructions sent", null);
            } catch (RuntimeException ex) {
                passwordResetTokenRepository.delete(resetToken);
                recordAudit("PASSWORD_RESET_DELIVERY_FAILED", normalizedEmail, "FAILURE", "Reset email delivery failed", null);
                log.warn("Password reset email delivery failed for account id {} ({})", user.getId(), ex.getClass().getSimpleName());
            }
        }

        return ForgotPasswordResponse.builder()
                .message("If an account exists for this email address, password reset instructions will be sent.")
                .build();
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        String normalizedEmail = request.getEmail() == null ? "" : request.getEmail().trim().toLowerCase(java.util.Locale.ROOT);
        String token = request.getToken().trim();

        IdentityPasswordResetToken resetToken = passwordResetTokenRepository.findByTokenHashForUpdate(hashResetToken(token))
                .orElseThrow(() -> new BadRequestException("Invalid or expired password reset token."));
        if ((request.getEmail() != null && !request.getEmail().isBlank()
                && !resetToken.getUser().getEmail().equalsIgnoreCase(normalizedEmail))
                || resetToken.getConsumedAt() != null) {
            throw new BadRequestException("Invalid or expired password reset token.");
        }

        if (Instant.now().isAfter(resetToken.getExpiresAt())) {
            throw new BadRequestException("Password reset token has expired. Please request a new link.");
        }

        IdentityUser user = resetToken.getUser();

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        user.setCredentialVersion(user.getCredentialVersion() + 1);
        userRepository.save(user);
        resetToken.setConsumedAt(Instant.now());
        passwordResetTokenRepository.save(resetToken);
        refreshTokenService.revokeAllUserTokens(user.getId(), "PASSWORD_RESET");

        recordAudit("PASSWORD_RESET_COMPLETED", normalizedEmail, "SUCCESS", "Password updated successfully", null);
        log.info("Password reset successfully completed for user: {}", normalizedEmail);
    }

    private String hashResetToken(String rawToken) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is required by the JVM", ex);
        }
    }

    private void recordAudit(String eventType, String email, String outcome, String details, String ip) {
        try {
            auditRecorder.record(eventType, email, outcome, details, ip);
        } catch (Exception ex) {
            log.warn("Could not save identity audit event {}; failureType={}", eventType, ex.getClass().getSimpleName());
        }
    }

    private String getClientIp(HttpServletRequest request) {
        if (request == null) return "127.0.0.1";
        String forwardedFor = request.getHeader("X-Forwarded-For");
        String caller = request.getHeader(InternalTenantContext.HEADER_CALLER_SERVICE);
        String suppliedKey = request.getHeader(InternalTenantContext.HEADER_INTERNAL_KEY);
        String configuredKey = internalServiceProperties.getInternalServiceKey();
        if (forwardedFor != null && !forwardedFor.isBlank()
                && configuredKey != null && !configuredKey.isBlank()
                && suppliedKey != null
                && MessageDigest.isEqual(configuredKey.getBytes(StandardCharsets.UTF_8),
                suppliedKey.getBytes(StandardCharsets.UTF_8))
                && internalServiceProperties.isCallerAllowed(caller)) {
            String candidate = forwardedFor.trim();
            if (candidate.length() <= 45 && !candidate.contains(",") && isIpLiteral(candidate)) {
                return candidate;
            }
        }
        String remoteAddress = request.getRemoteAddr();
        return remoteAddress != null && remoteAddress.length() <= 45 && isIpLiteral(remoteAddress)
                ? remoteAddress : "127.0.0.1";
    }

    private boolean isIpLiteral(String value) {
        if (value == null || value.isBlank() || value.contains("%") || value.contains("\r")
                || value.contains("\n") || value.contains(" ")) {
            return false;
        }
        boolean numericAddress = value.matches("[0-9.]+") || value.matches("[0-9A-Fa-f:.]+");
        if (!numericAddress) return false;
        try {
            return InetAddress.getByName(value).getHostAddress() != null;
        } catch (UnknownHostException ex) {
            return false;
        }
    }

    public static String maskEmail(String email) {
        if (email == null || !email.contains("@")) return email;
        String[] parts = email.split("@", 2);
        String name = parts[0];
        String domain = parts[1];
        if (name.length() <= 2) {
            return name.charAt(0) + "*@" + domain;
        }
        return name.charAt(0) + "*".repeat(name.length() - 2) + name.charAt(name.length() - 1) + "@" + domain;
    }
}
