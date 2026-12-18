package com.hyrrapp.identity.service;

import com.hyrrapp.mfa.JdbcFactors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import com.hyrrapp.identity.repository.IdentityUserRepository;
import com.hyrrapp.identity.repository.IdentityTrustedDeviceRepository;

@Service
public class IdentityFactors extends JdbcFactors {
    private final IdentityUserRepository users;
    private final IdentityRefreshTokenService tokens;
    private final IdentityTrustedDeviceRepository devices;
    private final IdentityAuditRecorder logger;

    public IdentityFactors(JdbcTemplate jdbc, PasswordEncoder encoder, IdentityUserRepository users,
            IdentityRefreshTokenService tokens, IdentityTrustedDeviceRepository devices,
            IdentityAuditRecorder logger) {
        super(jdbc, encoder);
        this.users = users;
        this.tokens = tokens;
        this.devices = devices;
        this.logger = logger;
    }

    @Override protected Owner lock(long id) {
        var user = users.findByIdForUpdate(id).orElseThrow();
        if (!user.isEnabled() || (user.getLockedUntil() != null
                && user.getLockedUntil().isAfter(java.time.LocalDateTime.now()))) throw new org.springframework.security.access.AccessDeniedException("Account unavailable");
        return new Owner(user.getEmail(), user.getPassword(), user.getRole(), user.isTwoFactorEnabled(), user.getCredentialVersion());
    }

    @Override protected void activate(long id) {
        var user = users.findByIdForUpdate(id).orElseThrow();
        user.setTwoFactorEnabled(true);
        users.saveAndFlush(user);
    }

    @Override protected void invalidateSessions(long id, String reason) {
        tokens.revokeAllUserTokens(id, reason);
        var user = users.findByIdForUpdate(id).orElseThrow();
        user.setCredentialVersion(user.getCredentialVersion() + 1);
        users.saveAndFlush(user);
        devices.revokeAllForUser(id, java.time.Instant.now());
    }

    @Override protected void audit(String email, String event, String details) {
        logger.record(event, email, "SUCCESS", details, null);
    }
}
