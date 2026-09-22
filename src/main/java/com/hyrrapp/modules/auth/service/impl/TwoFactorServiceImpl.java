package com.hyrrapp.modules.auth.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.dto.AuthResponse;
import com.hyrrapp.modules.auth.dto.OtpResponse;
import com.hyrrapp.modules.auth.dto.TwoFactorStatusResponse;
import com.hyrrapp.modules.auth.dto.UserResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.auth.service.OtpService;
import com.hyrrapp.modules.auth.service.TwoFactorService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class TwoFactorServiceImpl implements TwoFactorService {

    private final OtpService otpService;
    private final UserRepository userRepository;
    private final JwtTokenProvider tokenProvider;
    private final PasswordEncoder passwordEncoder;

    /** Holds pending 2FA sessions: tempToken → { email, expiresAt } */
    private final Map<String, PendingSession> pendingSessions = new ConcurrentHashMap<>();

    private static class PendingSession {
        final String email;
        final Instant expiresAt;

        PendingSession(String email) {
            this.email = email;
            this.expiresAt = Instant.now().plusSeconds(600); // 10 minutes
        }
    }

    // ── Initiate ──────────────────────────────────────────────────────────────

    @Override
    public String initiate(String email) {
        evictExpired();
        String tempToken = UUID.randomUUID().toString();
        pendingSessions.put(tempToken, new PendingSession(email));
        otpService.sendOtp(email);
        log.info("[2FA] Initiated 2FA session for {}, tempToken={}", email, tempToken);
        return tempToken;
    }

    // ── Verify & Issue JWT ─────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public AuthResponse verifyAndIssueToken(String tempToken, String code) {
        PendingSession session = resolveSession(tempToken);

        OtpResponse result = otpService.verifyOtp(session.email, code);
        if (!result.isVerified()) {
            throw new BadRequestException(result.getMessage());
        }

        pendingSessions.remove(tempToken);

        User user = userRepository.findByEmail(session.email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", session.email));

        UserPrincipal principal = UserPrincipal.create(user);
        String jwt = tokenProvider.generateTokenFromUserDetails(principal);

        UserResponse userResponse = UserResponse.fromEntity(user);
        log.info("[2FA] Verification successful for {}, JWT issued.", session.email);

        return AuthResponse.of(jwt, tokenProvider.getExpirationMs(), userResponse);
    }

    // ── Resend ─────────────────────────────────────────────────────────────────

    @Override
    public void resend(String tempToken) {
        PendingSession session = resolveSession(tempToken);
        otpService.sendOtp(session.email);
        log.info("[2FA] OTP resent for {}", session.email);
    }

    // ── Status / Enable / Disable ──────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public TwoFactorStatusResponse getStatus(String email) {
        User user = requireUser(email);
        return buildStatus(user);
    }

    @Override
    @Transactional
    public TwoFactorStatusResponse enable(String email) {
        User user = requireUser(email);
        user.setTwoFactorEnabled(true);
        userRepository.save(user);
        log.info("[2FA] Enabled for {}", email);
        return buildStatus(user);
    }

    @Override
    @Transactional
    public TwoFactorStatusResponse disable(String email, String password) {
        User user = requireUser(email);
        if (password == null || password.isBlank()) {
            throw new BadRequestException("Password is required to disable two-factor authentication.");
        }
        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new BadRequestException("Incorrect password. Cannot disable two-factor authentication.");
        }
        user.setTwoFactorEnabled(false);
        userRepository.save(user);
        log.info("[2FA] Disabled for {}", email);
        return buildStatus(user);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private PendingSession resolveSession(String tempToken) {
        evictExpired();
        PendingSession session = pendingSessions.get(tempToken);
        if (session == null) {
            throw new BadRequestException("Session expired or invalid. Please sign in again.");
        }
        if (Instant.now().isAfter(session.expiresAt)) {
            pendingSessions.remove(tempToken);
            throw new BadRequestException("Verification session expired. Please sign in again.");
        }
        return session;
    }

    private void evictExpired() {
        Instant now = Instant.now();
        Iterator<Map.Entry<String, PendingSession>> it = pendingSessions.entrySet().iterator();
        while (it.hasNext()) {
            if (now.isAfter(it.next().getValue().expiresAt)) it.remove();
        }
    }

    private User requireUser(String email) {
        return userRepository.findByEmail(email.trim().toLowerCase())
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }

    private TwoFactorStatusResponse buildStatus(User user) {
        return TwoFactorStatusResponse.builder()
                .twoFactorEnabled(user.isTwoFactorEnabled())
                .email(user.getEmail())
                .maskedEmail(maskEmail(user.getEmail()))
                .build();
    }

    public static String maskEmail(String email) {
        if (email == null || !email.contains("@")) return email;
        String[] parts = email.split("@", 2);
        String local = parts[0];
        String domain = parts[1];
        if (local.length() <= 2) return local.charAt(0) + "***@" + domain;
        return local.charAt(0) + "***" + local.charAt(local.length() - 1) + "@" + domain;
    }
}
