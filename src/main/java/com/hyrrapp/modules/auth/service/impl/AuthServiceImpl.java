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
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.auth.service.AuthService;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider tokenProvider;
    private final EmailCommunicationService emailCommunicationService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.auth.service.TokenBlacklistService tokenBlacklistService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.auth.service.RefreshTokenService refreshTokenService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger auditLogger;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.referral.service.ReferralAttributionService> referralAttributionServiceProvider;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.referral.credits.service.HirrCreditWalletService> creditWalletServiceProvider;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private org.springframework.beans.factory.ObjectProvider<com.hyrrapp.common.sso.service.EnterpriseSsoService> enterpriseSsoServiceProvider;

    private static final int MAX_RESET_TOKENS = 10_000;

    private static class ResetTokenEntry {
        final String email;
        final String token;
        final Instant expiresAt;

        ResetTokenEntry(String email, String token, Instant expiresAt) {
            this.email = email;
            this.token = token;
            this.expiresAt = expiresAt;
        }
    }

    private final Map<String, ResetTokenEntry> resetTokenCache = new ConcurrentHashMap<>();

    @Scheduled(fixedDelay = 60000)
    public void cleanupExpiredResetTokens() {
        Instant now = Instant.now();
        int initialSize = resetTokenCache.size();
        resetTokenCache.entrySet().removeIf(e -> now.isAfter(e.getValue().expiresAt));
        int removed = initialSize - resetTokenCache.size();
        if (removed > 0) {
            log.debug("Cleaned up {} expired password reset tokens", removed);
        }
    }

    @Override
    @Transactional
    public UserResponse register(RegisterRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();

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

        if (user.isTwoFactorEnabled()) {
            log.info("User {} has 2FA enabled. Requiring 2FA verification.", user.getEmail());
            return AuthResponse.builder()
                    .requiresTwoFactor(true)
                    .twoFactorEmail(user.getEmail())
                    .build();
        }

        SecurityContextHolder.getContext().setAuthentication(authentication);

        String token = tokenProvider.generateToken(authentication);

        UserResponse userResponse = UserResponse.builder()
                .id(userPrincipal.getId())
                .firstName(userPrincipal.getFirstName())
                .lastName(userPrincipal.getLastName())
                .email(userPrincipal.getUsername())
                .role(userPrincipal.getRole())
                .build();

        log.info("User logged in successfully: {}", user.getEmail());

        if (tokenBlacklistService != null) {
            tokenBlacklistService.clearRevocationsForUser(user.getEmail());
        }

        String rawRefreshToken = null;
        if (refreshTokenService != null) {
            try {
                com.hyrrapp.modules.auth.dto.RefreshTokenResult rtResult =
                        refreshTokenService.createRefreshToken(user, getCurrentHttpRequest());
                rawRefreshToken = rtResult.getRawToken();
            } catch (Exception ex) {
                log.warn("Could not issue refresh token for user {}: {}", user.getEmail(), ex.getMessage());
            }
        }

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
        String normalizedEmail = email.trim().toLowerCase();
        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", normalizedEmail));

        return UserResponse.fromEntity(user);
    }

    @Override
    public ForgotPasswordResponse forgotPassword(ForgotPasswordRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();
        Optional<User> optionalUser = userRepository.findByEmail(normalizedEmail);

        cleanupExpiredResetTokens();
        if (resetTokenCache.size() >= MAX_RESET_TOKENS) {
            var it = resetTokenCache.keySet().iterator();
            if (it.hasNext()) resetTokenCache.remove(it.next());
        }
        String token = UUID.randomUUID().toString();
        Instant expiresAt = Instant.now().plusSeconds(900); // 15 minutes validity
        resetTokenCache.put(token, new ResetTokenEntry(normalizedEmail, token, expiresAt));

        String resetLink = "http://localhost:8080/auth/reset-password/?token=" + token + "&email=" + normalizedEmail;

        if (optionalUser.isPresent()) {
            User user = optionalUser.get();
            try {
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
                log.info("Sent password reset email to {}", normalizedEmail);
            } catch (Exception ex) {
                log.warn("SMTP email sending failed or email service disabled for {}: {}", normalizedEmail, ex.getMessage());
            }
        } else {
            log.info("Password reset requested for non-existent email {}", normalizedEmail);
        }

        return ForgotPasswordResponse.builder()
                .email(normalizedEmail)
                .message("If an account exists for " + normalizedEmail + ", a password reset link has been sent.")
                .resetToken(token)
                .resetLink(resetLink)
                .build();
    }

    @Override
    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();
        String token = request.getToken().trim();

        ResetTokenEntry entry = resetTokenCache.get(token);
        if (entry == null || !entry.email.equalsIgnoreCase(normalizedEmail)) {
            throw new BadRequestException("Invalid or expired password reset token.");
        }

        if (Instant.now().isAfter(entry.expiresAt)) {
            resetTokenCache.remove(token);
            throw new BadRequestException("Password reset token has expired. Please request a new link.");
        }

        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", normalizedEmail));

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        resetTokenCache.remove(token);

        if (refreshTokenService != null) {
            refreshTokenService.revokeAllUserTokens(user.getId(), "PASSWORD_RESET");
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
}
