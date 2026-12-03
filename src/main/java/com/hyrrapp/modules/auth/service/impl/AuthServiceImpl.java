package com.hyrrapp.modules.auth.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.dto.AuthResponse;
import com.hyrrapp.modules.auth.dto.ForgotPasswordRequest;
import com.hyrrapp.modules.auth.dto.ForgotPasswordResponse;
import com.hyrrapp.modules.auth.dto.LoginRequest;
import com.hyrrapp.modules.auth.dto.RegisterRequest;
import com.hyrrapp.modules.auth.dto.ResetPasswordRequest;
import com.hyrrapp.modules.auth.dto.UserResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.entity.PasswordResetToken;
import com.hyrrapp.modules.auth.repository.PasswordResetTokenRepository;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.auth.service.AuthService;
import com.hyrrapp.modules.auth.service.DeviceTrustService;
import com.hyrrapp.common.iam.entity.UserSecurityProfileEntity;
import com.hyrrapp.common.iam.repository.UserSecurityProfileRepository;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Service
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider tokenProvider;
    private final EmailCommunicationService emailCommunicationService;
    private final UserSecurityProfileRepository userSecurityProfileRepository;

    private static final int MAX_FAILED_LOGIN_ATTEMPTS = 5;
    private static final long ACCOUNT_LOCK_MINUTES = 15;

    @Autowired
    public AuthServiceImpl(UserRepository userRepository,
                           PasswordResetTokenRepository passwordResetTokenRepository,
                           PasswordEncoder passwordEncoder,
                           AuthenticationManager authenticationManager,
                           JwtTokenProvider tokenProvider,
                           EmailCommunicationService emailCommunicationService,
                           UserSecurityProfileRepository userSecurityProfileRepository) {
        this.userRepository = userRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.tokenProvider = tokenProvider;
        this.emailCommunicationService = emailCommunicationService;
        this.userSecurityProfileRepository = userSecurityProfileRepository;
    }

    /** Keeps legacy test construction source-compatible; the persistence-backed cleanup is disabled for that harness. */
    public AuthServiceImpl(UserRepository userRepository,
                           PasswordEncoder passwordEncoder,
                           AuthenticationManager authenticationManager,
                           JwtTokenProvider tokenProvider,
                           EmailCommunicationService emailCommunicationService) {
        this(userRepository, null, passwordEncoder, authenticationManager, tokenProvider,
                emailCommunicationService, null);
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.auth.service.TokenBlacklistService tokenBlacklistService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.auth.service.RefreshTokenService refreshTokenService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private DeviceTrustService deviceTrustService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger auditLogger;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.referral.service.ReferralAttributionService> referralAttributionServiceProvider;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.referral.credits.service.HirrCreditWalletService> creditWalletServiceProvider;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private org.springframework.beans.factory.ObjectProvider<com.hyrrapp.common.sso.service.EnterpriseSsoService> enterpriseSsoServiceProvider;

    private static final SecureRandom RESET_TOKEN_RANDOM = new SecureRandom();

    @Value("${hyrrapp.auth.password-reset-url:http://localhost:8080/auth/reset-password/}")
    private String passwordResetUrl;

    @Scheduled(fixedDelay = 60000)
    @Transactional
    public void cleanupExpiredResetTokens() {
        if (passwordResetTokenRepository != null) {
            passwordResetTokenRepository.deleteExpiredOrConsumedBefore(Instant.now().minus(30, ChronoUnit.DAYS));
        }
    }

    @Override
    @Transactional
    public UserResponse register(RegisterRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase(java.util.Locale.ROOT);

        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new DuplicateResourceException("User with email '" + normalizedEmail + "' already exists");
        }

        String fName = request.getFirstName() != null && !request.getFirstName().isBlank()
                ? request.getFirstName().trim()
                : (normalizedEmail.contains("@") ? normalizedEmail.substring(0, normalizedEmail.indexOf('@')) : normalizedEmail);

        String lName = request.getLastName() != null ? request.getLastName().trim() : "";

        User user = User.builder()
                .name((fName + " " + lName).trim())
                .firstName(fName)
                .lastName(lName)
                .email(normalizedEmail)
                .password(passwordEncoder.encode(request.getPassword()))
                .role(Role.USER) // Strict requirement: Always default to USER, never allow ADMIN from registration
                .active(true)
                .build();

        User savedUser = userRepository.save(user);
        log.info("Successfully registered new user with ID: {} and email: {}", savedUser.getId(), savedUser.getEmail());

        // Send Welcome Email
        try {
            Map<String, Object> vars = new HashMap<>();
            vars.put("name", savedUser.getFirstName() != null ? savedUser.getFirstName() : savedUser.getName());
            vars.put("firstName", savedUser.getFirstName());
            vars.put("email", savedUser.getEmail());

            SendEmailRequest emailReq = SendEmailRequest.builder()
                    .recipientEmail(savedUser.getEmail())
                    .recipientName(savedUser.getName())
                    .subject("Welcome to Hyrr!")
                    .emailType(EmailType.WELCOME)
                    .templateVariables(vars)
                    .build();

            emailCommunicationService.sendEmail(emailReq);
            log.info("Sent welcome email to {}", savedUser.getEmail());
        } catch (Exception ex) {
            log.warn("Failed to send welcome email to {}: {}", savedUser.getEmail(), ex.getMessage());
        }

        // Module 16: Associate first-touch referral attribution if referralToken is provided
        if (request.getReferralToken() != null && !request.getReferralToken().isBlank() && referralAttributionServiceProvider != null) {
            try {
                com.hyrrapp.modules.referral.service.ReferralAttributionService attrService = referralAttributionServiceProvider.getIfAvailable();
                if (attrService != null) {
                    com.hyrrapp.modules.referral.dto.EstablishAttributionRequest attrReq = com.hyrrapp.modules.referral.dto.EstablishAttributionRequest.builder()
                            .referralToken(request.getReferralToken().trim())
                            .candidateUserId(savedUser.getId())
                            .candidateEmail(savedUser.getEmail())
                            .attributionSource(com.hyrrapp.modules.referral.model.AttributionSource.CANDIDATE_REGISTRATION)
                            .build();
                    attrService.establishAttribution(null, attrReq);
                    log.info("Established first-touch referral attribution for newly registered candidate id={}", savedUser.getId());
                }
            } catch (Exception ex) {
                log.warn("Failed to establish referral attribution on registration for user {}: {}", savedUser.getId(), ex.getMessage());
            }
        }

        // Module 60: Provision zero-balance individual Hirr Credits wallet without failing registration on wallet error
        if (creditWalletServiceProvider != null) {
            try {
                com.hyrrapp.modules.referral.credits.service.HirrCreditWalletService walletService = creditWalletServiceProvider.getIfAvailable();
                if (walletService != null && savedUser.getId() != null) {
                    walletService.provisionIndividualWallet(
                            savedUser.getId(),
                            com.hyrrapp.modules.referral.credits.enums.WalletProvisioningSource.USER_REGISTRATION,
                            null
                    );
                }
            } catch (Exception ex) {
                log.warn("Failed to provision individual Hirr Credits wallet during registration for user {}: {}", savedUser.getId(), ex.getMessage());
            }
        }

        return UserResponse.fromEntity(savedUser);
    }

    @Override
    @Transactional
    public AuthResponse login(LoginRequest request) {
        String identifier = request.getEmail().trim();
        User knownUser = userRepository.findByEmail(identifier.toLowerCase(java.util.Locale.ROOT))
                .or(() -> userRepository.findByNameIgnoreCase(identifier))
                .orElse(null);
        enforceAccountLock(knownUser);

        // Module 133: Enforce company SSO policy (INV-SSO-06)
        if (enterpriseSsoServiceProvider != null && enterpriseSsoServiceProvider.getIfAvailable() != null) {
            if (enterpriseSsoServiceProvider.getIfAvailable().isSsoRequiredForEmail(identifier)) {
                log.warn("Password login rejected for [{}] due to enforced corporate SSO policy (INV-SSO-06)", identifier);
                throw new BusinessException("SSO_REQUIRED: Enterprise Single Sign-On is required for this account. Please authenticate via your company identity provider.");
            }
        }

        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(identifier, request.getPassword())
            );
        } catch (Exception ex) {
            recordFailedLogin(knownUser);
            if (auditLogger != null) {
                auditLogger.logSecurityEvent(
                        com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger.EventType.AUTHENTICATION_FAILED,
                        identifier,
                        com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger.Outcome.FAILURE,
                        "Authentication failed: invalid credentials",
                        getCurrentHttpRequest()
                );
            }
            throw ex;
        }

        UserPrincipal userPrincipal = (UserPrincipal) authentication.getPrincipal();
        User user = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userPrincipal.getId()));
        resetFailedLogin(user);

        if (passwordEncoder.upgradeEncoding(user.getPassword())) {
            user.setPassword(passwordEncoder.encode(request.getPassword()));
            userRepository.save(user);
            log.info("Upgraded password hash for user id {}", user.getId());
        }

        boolean trustedDevice = user.isTwoFactorEnabled()
                && deviceTrustService != null
                && deviceTrustService.isTrustedDevice(user.getId(), getCurrentHttpRequest());
        if (user.isTwoFactorEnabled() && !trustedDevice) {
            log.info("User {} has 2FA enabled. Requiring 2FA verification.", user.getEmail());
            return AuthResponse.builder()
                    .requiresTwoFactor(true)
                    .twoFactorEmail(user.getEmail())
                    .twoFactorCredentialVersion(user.getCredentialVersion())
                    .build();
        }

        SecurityContextHolder.getContext().setAuthentication(authentication);

        UserResponse userResponse = UserResponse.builder()
                .id(userPrincipal.getId())
                .firstName(userPrincipal.getFirstName())
                .lastName(userPrincipal.getLastName())
                .email(userPrincipal.getUsername())
                .role(userPrincipal.getRole())
                .build();

        log.info("User logged in successfully: {}", user.getEmail());

        String rawRefreshToken = null;
        String sessionId = null;
        if (refreshTokenService != null) {
            com.hyrrapp.modules.auth.dto.RefreshTokenResult rtResult =
                    refreshTokenService.createRefreshToken(user, getCurrentHttpRequest());
            rawRefreshToken = rtResult.getRawToken();
            sessionId = rtResult.getSessionId();
        }
        String token = sessionId != null
                ? tokenProvider.generateTokenFromUserDetails(userPrincipal, sessionId)
                : tokenProvider.generateToken(authentication);

        if (auditLogger != null) {
            auditLogger.logSecurityEvent(
                    com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger.EventType.AUTHENTICATION_SUCCESS,
                    user.getEmail(),
                    com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger.Outcome.SUCCESS,
                    "User authenticated successfully",
                    getCurrentHttpRequest()
            );
        }

        return rawRefreshToken != null
                ? AuthResponse.of(token, rawRefreshToken, tokenProvider.getExpirationMs(), userResponse)
                : AuthResponse.of(token, tokenProvider.getExpirationMs(), userResponse);
    }

    private void enforceAccountLock(User user) {
        if (userSecurityProfileRepository == null || user == null) return;
        UserSecurityProfileEntity profile = userSecurityProfileRepository.findByUserId(user.getId()).orElse(null);
        if (profile != null && profile.isLocked()) {
            throw new LockedException("Account is temporarily locked. Please try again later.");
        }
    }

    private void recordFailedLogin(User user) {
        if (userSecurityProfileRepository == null || user == null) return;
        UserSecurityProfileEntity profile = userSecurityProfileRepository.findByUserIdForUpdate(user.getId())
                .orElseGet(() -> UserSecurityProfileEntity.builder().userId(user.getId()).build());
        int failures = Math.max(0, profile.getFailedLoginCount() == null ? 0 : profile.getFailedLoginCount()) + 1;
        profile.setFailedLoginCount(failures);
        if (failures >= MAX_FAILED_LOGIN_ATTEMPTS) {
            profile.setLockedUntil(Instant.now().plus(ACCOUNT_LOCK_MINUTES, ChronoUnit.MINUTES));
            profile.setSecurityFlags("ACCOUNT_LOCKED_AFTER_FAILED_LOGIN");
            if (auditLogger != null) {
                auditLogger.logSecurityEvent(
                        com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger.EventType.ACCOUNT_LOCKED_OR_DISABLED,
                        user.getEmail(),
                        com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger.Outcome.SECURITY_ALERT,
                        "Account temporarily locked after repeated authentication failures",
                        getCurrentHttpRequest());
            }
        }
        userSecurityProfileRepository.save(profile);
    }

    private void resetFailedLogin(User user) {
        if (userSecurityProfileRepository == null || user == null) return;
        userSecurityProfileRepository.findByUserId(user.getId()).ifPresent(profile -> {
            if ((profile.getFailedLoginCount() != null && profile.getFailedLoginCount() > 0)
                    || profile.getLockedUntil() != null) {
                profile.setFailedLoginCount(0);
                profile.setLockedUntil(null);
                profile.setSecurityFlags(null);
                userSecurityProfileRepository.save(profile);
            }
        });
    }

    private jakarta.servlet.http.HttpServletRequest getCurrentHttpRequest() {
        try {
            org.springframework.web.context.request.RequestAttributes attrs =
                    org.springframework.web.context.request.RequestContextHolder.getRequestAttributes();
            if (attrs instanceof org.springframework.web.context.request.ServletRequestAttributes servletAttrs) {
                return servletAttrs.getRequest();
            }
        } catch (Exception ignored) {}
        return null;
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(String email) {
        String normalizedEmail = email.trim().toLowerCase(java.util.Locale.ROOT);
        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", normalizedEmail));

        return UserResponse.fromEntity(user);
    }

    @Override
    @Transactional
    public ForgotPasswordResponse forgotPassword(ForgotPasswordRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase(java.util.Locale.ROOT);
        // Keep the token table bounded during normal traffic. The scheduled job remains
        // the backstop for accounts that never request another reset.
        if (passwordResetTokenRepository != null) {
            passwordResetTokenRepository.deleteExpiredOrConsumedBefore(
                    Instant.now().minus(30, ChronoUnit.DAYS));
        }
        if (auditLogger != null) {
            auditLogger.logSecurityEvent(
                    com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger.EventType.PASSWORD_RESET_REQUESTED,
                    normalizedEmail,
                    com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger.Outcome.SUCCESS,
                    "Password reset requested; account existence is not disclosed",
                    getCurrentHttpRequest()
            );
        }
        Optional<User> optionalUser = userRepository.findByEmail(normalizedEmail);

        if (optionalUser.isPresent()) {
            User user = userRepository.findByIdForUpdate(optionalUser.get().getId()).orElseThrow();
            if (passwordResetTokenRepository.existsByUserIdAndCreatedAtAfter(user.getId(), Instant.now().minus(60, ChronoUnit.SECONDS))) {
                return ForgotPasswordResponse.builder()
                        .message("If an account exists for this email address, password reset instructions will be sent.")
                        .build();
            }
            PasswordResetToken resetToken = new PasswordResetToken();
            try {
                byte[] randomBytes = new byte[32];
                RESET_TOKEN_RANDOM.nextBytes(randomBytes);
                String token = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
                passwordResetTokenRepository.deleteOutstandingForUser(user.getId());
                resetToken.setUser(user);
                resetToken.setTokenHash(hashResetToken(token));
                resetToken.setExpiresAt(Instant.now().plus(15, ChronoUnit.MINUTES));
                passwordResetTokenRepository.save(resetToken);
                String fragmentSeparator = passwordResetUrl.contains("#") ? "&" : "#";
                String resetLink = passwordResetUrl + fragmentSeparator + "token=" + token;
                Map<String, Object> vars = new HashMap<>();
                vars.put("name", user.getFirstName() != null ? user.getFirstName() : user.getName());
                vars.put("resetLink", resetLink);
                vars.put("token", token);

                SendEmailRequest emailReq = SendEmailRequest.builder()
                        .recipientEmail(normalizedEmail)
                        .recipientName(user.getName() != null ? user.getName() : normalizedEmail)
                        .subject("Password Reset Request - Hyrr")
                        .emailType(EmailType.PASSWORD_RESET)
                        .templateVariables(vars)
                        .build();

                emailCommunicationService.sendEmail(emailReq);
                log.info("Sent password reset email for account id {}", user.getId());
            } catch (Exception ex) {
                if (resetToken.getId() != null) {
                    passwordResetTokenRepository.delete(resetToken);
                }
                log.warn("Password reset email delivery failed for account id {} ({})", user.getId(), ex.getClass().getSimpleName());
            }
        }

        return ForgotPasswordResponse.builder()
                .message("If an account exists for this email address, password reset instructions will be sent.")
                .build();
    }

    @Override
    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        String normalizedEmail = request.getEmail() == null ? "" : request.getEmail().trim().toLowerCase(java.util.Locale.ROOT);
        String token = request.getToken().trim();

        PasswordResetToken resetToken = passwordResetTokenRepository.findByTokenHashForUpdate(hashResetToken(token))
                .orElseThrow(() -> new BadRequestException("Invalid or expired password reset token."));
        if ((request.getEmail() != null && !request.getEmail().isBlank()
                && !resetToken.getUser().getEmail().equalsIgnoreCase(normalizedEmail))
                || resetToken.getConsumedAt() != null) {
            throw new BadRequestException("Invalid or expired password reset token.");
        }

        if (Instant.now().isAfter(resetToken.getExpiresAt())) {
            throw new BadRequestException("Password reset token has expired. Please request a new link.");
        }

        User user = resetToken.getUser();

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        user.setCredentialVersion(user.getCredentialVersion() + 1);
        userRepository.save(user);
        resetToken.setConsumedAt(Instant.now());
        passwordResetTokenRepository.save(resetToken);

        if (refreshTokenService != null) {
            refreshTokenService.revokeAllUserTokens(user.getId(), "PASSWORD_RESET");
        }
        if (deviceTrustService != null) {
            deviceTrustService.revokeAllForUser(user.getId());
        }
        if (auditLogger != null) {
            auditLogger.logSecurityEvent(
                    com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger.EventType.PASSWORD_RESET_COMPLETED,
                    user.getEmail(),
                    com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger.Outcome.SUCCESS,
                    "Password reset successfully completed",
                    null
            );
        }
        log.info("Password reset successfully completed for user: {}", normalizedEmail);
    }

    private String hashResetToken(String rawToken) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is required by the JVM", ex);
        }
    }
}
