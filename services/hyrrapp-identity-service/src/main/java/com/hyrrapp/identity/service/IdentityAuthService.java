package com.hyrrapp.identity.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.identity.dto.*;
import com.hyrrapp.identity.entity.IdentityAuditEvent;
import com.hyrrapp.identity.entity.IdentityUser;
import com.hyrrapp.identity.entity.Role;
import com.hyrrapp.identity.repository.IdentityAuditEventRepository;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class IdentityAuthService {

    private final IdentityUserRepository userRepository;
    private final IdentityAuditEventRepository auditEventRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final IdentityJwtTokenProvider tokenProvider;
    private final IdentityRefreshTokenService refreshTokenService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.identity.client.ProfileProvisioningClient profileProvisioningClient;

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
        String identifier = request.getEmail().trim().toLowerCase();

        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(identifier, request.getPassword())
            );
        } catch (BadCredentialsException ex) {
            recordAudit("AUTHENTICATION_FAILED", identifier, "FAILURE", "Invalid credentials", getClientIp(httpRequest));
            throw new BadCredentialsException("Invalid username or password");
        } catch (Exception ex) {
            recordAudit("AUTHENTICATION_FAILED", identifier, "FAILURE", ex.getMessage(), getClientIp(httpRequest));
            throw ex;
        }

        IdentityUserPrincipal userPrincipal = (IdentityUserPrincipal) authentication.getPrincipal();
        IdentityUser user = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userPrincipal.getId()));

        if (!user.isEnabled()) {
            recordAudit("AUTHENTICATION_BLOCKED", identifier, "FAILURE", "Account disabled or expired", getClientIp(httpRequest));
            throw new UnauthorizedException("User account is disabled or expired");
        }

        if (user.isTwoFactorEnabled()) {
            log.info("User {} requires 2FA", user.getEmail());
            String tempToken = UUID.randomUUID().toString();
            recordAudit("2FA_INITIATED", identifier, "SUCCESS", "2FA challenge required", getClientIp(httpRequest));
            return AuthResponse.twoFactorRequired(tempToken, maskEmail(user.getEmail()));
        }

        SecurityContextHolder.getContext().setAuthentication(authentication);

        String token = tokenProvider.generateToken(authentication);
        String rawRefreshToken = refreshTokenService.createRefreshToken(user, httpRequest);

        recordAudit("AUTHENTICATION_SUCCESS", identifier, "SUCCESS", "User authenticated successfully", getClientIp(httpRequest));

        return AuthResponse.of(token, rawRefreshToken, tokenProvider.getExpirationMs(), UserResponse.fromEntity(user));
    }

    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(String email) {
        String normalizedEmail = email.trim().toLowerCase();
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

    public ForgotPasswordResponse forgotPassword(ForgotPasswordRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();
        Optional<IdentityUser> userOpt = userRepository.findByEmail(normalizedEmail);

        String token = UUID.randomUUID().toString();
        Instant expiresAt = Instant.now().plusSeconds(900); // 15 min validity
        resetTokenCache.put(token, new ResetTokenEntry(normalizedEmail, token, expiresAt));

        String resetLink = "http://localhost:8080/auth/reset-password/?token=" + token + "&email=" + normalizedEmail;
        log.info("Password reset token generated for: {}", normalizedEmail);

        recordAudit("PASSWORD_RESET_REQUESTED", normalizedEmail, "SUCCESS", "Reset token issued", null);

        return ForgotPasswordResponse.builder()
                .email(normalizedEmail)
                .message("If an account exists for " + normalizedEmail + ", a password reset link has been sent.")
                .resetToken(token)
                .resetLink(resetLink)
                .build();
    }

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

        IdentityUser user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", normalizedEmail));

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        resetTokenCache.remove(token);
        refreshTokenService.revokeAllUserTokens(user.getId(), "PASSWORD_RESET");

        recordAudit("PASSWORD_RESET_COMPLETED", normalizedEmail, "SUCCESS", "Password updated successfully", null);
        log.info("Password reset successfully completed for user: {}", normalizedEmail);
    }

    private void recordAudit(String eventType, String email, String outcome, String details, String ip) {
        try {
            IdentityAuditEvent event = IdentityAuditEvent.builder()
                    .eventType(eventType)
                    .userEmail(email)
                    .outcome(outcome)
                    .details(details)
                    .ipAddress(ip)
                    .createdAt(Instant.now())
                    .build();
            auditEventRepository.save(event);
        } catch (Exception ex) {
            log.warn("Could not save audit event {}: {}", eventType, ex.getMessage());
        }
    }

    private String getClientIp(HttpServletRequest request) {
        if (request == null) return "127.0.0.1";
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isBlank()) {
            ip = request.getRemoteAddr();
        }
        return ip != null ? ip : "127.0.0.1";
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
