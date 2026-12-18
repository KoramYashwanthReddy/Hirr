package com.hyrrapp.modules.auth.service.impl;

import com.hyrrapp.mfa.JdbcFactors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.service.DeviceTrustService;
import com.hyrrapp.modules.auth.service.RefreshTokenService;

@Service
public class JdbcAuthenticatorService extends JdbcFactors {
    private final UserRepository users;
    private final RefreshTokenService tokens;
    private final DeviceTrustService devices;
    private final AuthSecurityAuditLogger logger;

    public JdbcAuthenticatorService(JdbcTemplate jdbc, PasswordEncoder encoder, UserRepository users,
            RefreshTokenService tokens, DeviceTrustService devices,
            AuthSecurityAuditLogger logger) {
        super(jdbc, encoder);
        this.users = users;
        this.tokens = tokens;
        this.devices = devices;
        this.logger = logger;
    }

    @Override protected Owner lock(long id) {
        var user = users.findByIdForUpdate(id).orElseThrow();
        if (!user.isEnabled() || user.isDeleted() || (user.getLockedUntil() != null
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
        devices.revokeAllForUser(id);
    }

    @Override protected void audit(String email, String event, String details) {
        logger.logSecurityEvent(AuthSecurityAuditLogger.EventType.valueOf(event), email, AuthSecurityAuditLogger.Outcome.SUCCESS, details, null);
    }
}
