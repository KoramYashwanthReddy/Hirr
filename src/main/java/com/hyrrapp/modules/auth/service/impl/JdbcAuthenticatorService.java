package com.hyrrapp.modules.auth.service.impl;

import com.hyrrapp.modules.auth.security.TotpSupport;
import com.hyrrapp.modules.auth.service.AuthenticatorService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.hyrrapp.modules.auth.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.beans.factory.annotation.Autowired;
import com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger;
import com.hyrrapp.modules.auth.service.RefreshTokenService;
import com.hyrrapp.modules.auth.service.DeviceTrustService;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

/** JDBC adapter for the Phase 2 relations. Disabled until the live schema gate has approved them. */
@Service
public class JdbcAuthenticatorService implements AuthenticatorService {
    private final JdbcTemplate jdbc;
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;
    private final SecureRandom random = new SecureRandom();
    @Value("${hyrrapp.auth.authenticator-storage-enabled:false}") private boolean enabled;
    @Value("${hyrrapp.auth.totp-encryption-key:}") private String encryptionKey;
    @Value("${hyrrapp.auth.recovery-code-hmac-key:}") private String recoveryKey;
    @Value("${hyrrapp.auth.totp-encryption-key-id:primary}") private String keyId;
    @Autowired(required = false) private AuthSecurityAuditLogger auditLogger;

    public JdbcAuthenticatorService(JdbcTemplate jdbc, UserRepository users, PasswordEncoder passwordEncoder,
                                    RefreshTokenService refreshTokenService) {
        this.jdbc = jdbc; this.users = users; this.passwordEncoder = passwordEncoder; this.refreshTokenService = refreshTokenService;
    }
    @Autowired(required = false) private DeviceTrustService deviceTrustService;

    @Override public boolean isEnabled() { return enabled; }

    @Override @Transactional
    public TotpEnrollment beginTotp(long userId, String accountName, String displayName, String currentPassword) {
        requireReady();
        requireRecentPassword(userId, currentPassword);
        String ref = UUID.randomUUID().toString();
        byte[] secret = TotpSupport.newSecret();
        jdbc.update("UPDATE authenticators SET status='REVOKED',revoked_at=CURRENT_TIMESTAMP,totp_secret_ciphertext=NULL " +
                "WHERE user_id=? AND factor_type='TOTP' AND status='PENDING'", userId);
        jdbc.update("INSERT INTO authenticators (credential_ref,user_id,factor_type,display_name,totp_secret_ciphertext,encryption_key_id,status,created_at) " +
                "VALUES (?::uuid,?,'TOTP',?,?,?,'PENDING',CURRENT_TIMESTAMP)",
                ref, userId, displayName.trim(), encrypt(secret), keyId);
        String encoded = TotpSupport.base32(secret);
        java.util.Arrays.fill(secret, (byte) 0);
        return new TotpEnrollment(ref, encoded, TotpSupport.provisioningUri("HirrApp", accountName, encoded));
    }

    @Override @Transactional
    public void confirmTotp(long userId, String code) {
        requireReady();
        var user = users.findByIdForUpdate(userId).orElseThrow();
        TotpRow pending = jdbc.query("SELECT credential_ref::text,totp_secret_ciphertext,created_at FROM authenticators " +
                "WHERE user_id=? AND factor_type='TOTP' AND status='PENDING' ORDER BY created_at DESC LIMIT 1 FOR UPDATE",
                rs -> rs.next() ? new TotpRow(rs.getString(1), rs.getBytes(2), rs.getTimestamp(3).toInstant()) : null, userId);
        if (pending == null || pending.createdAt().isBefore(Instant.now().minusSeconds(600))) {
            throw new ResponseStatusException(HttpStatus.GONE, "Authenticator enrollment expired. Start again.");
        }
        byte[] secret = decrypt(pending.secretCiphertext());
        long counter = TotpSupport.matchingCounter(secret, code, Instant.now().getEpochSecond());
        java.util.Arrays.fill(secret, (byte) 0);
        if (counter < 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Authenticator code is invalid.");
        int changed = jdbc.update("UPDATE authenticators SET status='ACTIVE',totp_last_accepted_counter=?,last_used_at=CURRENT_TIMESTAMP " +
                "WHERE credential_ref=?::uuid AND user_id=? AND status='PENDING'", counter, pending.ref(), userId);
        if (changed != 1) throw new ResponseStatusException(HttpStatus.CONFLICT, "Authenticator enrollment changed. Retry.");
        user.setTwoFactorEnabled(true);
        users.save(user);
        invalidateSessions(userId, "TOTP_AUTHENTICATOR_ENROLLED");
        audit(user.getEmail(), AuthSecurityAuditLogger.EventType.TWO_FACTOR_ENABLED, "TOTP authenticator enrolled");
    }

    @Override @Transactional
    public boolean verifyTotpAndConsume(long userId, String code) {
        requireReady();
        List<TotpRow> rows = jdbc.query("SELECT credential_ref::text,totp_secret_ciphertext,totp_last_accepted_counter " +
                "FROM authenticators WHERE user_id=? AND factor_type='TOTP' AND status='ACTIVE' FOR UPDATE",
                (rs, n) -> new TotpRow(rs.getString(1), rs.getBytes(2), null, rs.getLong(3)), userId);
        for (TotpRow row : rows) {
            byte[] secret = decrypt(row.secretCiphertext());
            long counter = TotpSupport.matchingCounter(secret, code, Instant.now().getEpochSecond());
            java.util.Arrays.fill(secret, (byte) 0);
            if (counter <= row.lastCounter()) continue;
            int updated = jdbc.update("UPDATE authenticators SET totp_last_accepted_counter=?,last_used_at=CURRENT_TIMESTAMP " +
                    "WHERE credential_ref=?::uuid AND user_id=? AND status='ACTIVE' AND totp_last_accepted_counter < ?",
                    counter, row.ref(), userId, counter);
            if (updated == 1) return true;
        }
        return false;
    }

    @Override @Transactional
    public void revokeAllTotpForUser(long userId) {
        requireReady();
        jdbc.update("UPDATE authenticators SET status='REVOKED',revoked_at=CURRENT_TIMESTAMP,totp_secret_ciphertext=NULL " +
                "WHERE user_id=? AND factor_type='TOTP' AND status IN ('ACTIVE','PENDING')", userId);
    }

    @Override @Transactional(readOnly = true)
    public List<AuthenticatorSummary> list(long userId) {
        requireReady();
        return jdbc.query("SELECT credential_ref::text,factor_type,display_name,status,created_at,last_used_at " +
                "FROM authenticators WHERE user_id=? AND status<>'REVOKED' ORDER BY created_at",
                (rs, n) -> new AuthenticatorSummary(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
                        rs.getTimestamp(5).toInstant(), rs.getTimestamp(6) == null ? null : rs.getTimestamp(6).toInstant()), userId);
    }

    @Override @Transactional
    public void revoke(long userId, String credentialRef, String currentPassword) {
        requireReady();
        requireRecentPassword(userId, currentPassword);
        Integer activeStrongFactors = jdbc.queryForObject("SELECT COUNT(*) FROM authenticators WHERE user_id=? AND status='ACTIVE' " +
                "AND factor_type IN ('TOTP','WEBAUTHN')", Integer.class, userId);
        String targetType = jdbc.query("SELECT factor_type FROM authenticators WHERE credential_ref=?::uuid AND user_id=? AND status='ACTIVE'",
                rs -> rs.next() ? rs.getString(1) : null, credentialRef, userId);
        if (("TOTP".equals(targetType) || "WEBAUTHN".equals(targetType))
                && activeStrongFactors != null && activeStrongFactors <= 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Enroll a replacement phishing-resistant authenticator before removing the last active factor.");
        }
        int rows = jdbc.update("UPDATE authenticators SET status='REVOKED',revoked_at=CURRENT_TIMESTAMP,totp_secret_ciphertext=NULL " +
                "WHERE credential_ref=?::uuid AND user_id=? AND status IN ('ACTIVE','PENDING')", credentialRef, userId);
        if (rows != 1) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Authenticator not found.");
        invalidateSessions(userId, "AUTHENTICATOR_REVOKED");
        users.findById(userId).ifPresent(user -> audit(user.getEmail(), AuthSecurityAuditLogger.EventType.TWO_FACTOR_DISABLED,
                "Authenticator revoked by account owner"));
    }

    @Override @Transactional
    public List<String> regenerateRecoveryCodes(long userId, String currentPassword) {
        requireReady();
        requireRecentPassword(userId, currentPassword);
        var user = users.findById(userId).orElseThrow();
        if (!user.isTwoFactorEnabled()) throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Enable multi-factor authentication before generating recovery codes.");
        List<String> codes = new ArrayList<>(10);
        UUID set = UUID.randomUUID();
        jdbc.update("UPDATE auth_recovery_codes SET revoked_at=CURRENT_TIMESTAMP,replaced_by_set_id=? " +
                "WHERE user_id=? AND revoked_at IS NULL AND consumed_at IS NULL", set, userId);
        for (int i = 0; i < 10; i++) {
            byte[] bytes = new byte[16]; random.nextBytes(bytes);
            String code = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            codes.add(code);
            jdbc.update("INSERT INTO auth_recovery_codes(user_id,set_id,code_hash,hash_key_version,created_at) " +
                    "VALUES (?, ?, ?, 1, CURRENT_TIMESTAMP)", userId, set, hashRecovery(code));
            java.util.Arrays.fill(bytes, (byte) 0);
        }
        audit(user.getEmail(), AuthSecurityAuditLogger.EventType.TWO_FACTOR_VERIFICATION_SUCCESS,
                "Recovery codes regenerated; plaintext codes not retained");
        return codes;
    }

    @Override @Transactional
    public boolean consumeRecoveryCode(long userId, String code) {
        requireReady();
        if (code == null || code.length() > 64) return false;
        boolean consumed = jdbc.update("UPDATE auth_recovery_codes SET consumed_at=CURRENT_TIMESTAMP WHERE id=(" +
                "SELECT id FROM auth_recovery_codes WHERE user_id=? AND code_hash=? AND consumed_at IS NULL AND revoked_at IS NULL " +
                "ORDER BY created_at DESC LIMIT 1 FOR UPDATE SKIP LOCKED) AND consumed_at IS NULL AND revoked_at IS NULL",
                userId, hashRecovery(code)) == 1;
        if (consumed) users.findById(userId).ifPresent(user -> audit(user.getEmail(), AuthSecurityAuditLogger.EventType.TWO_FACTOR_VERIFICATION_SUCCESS,
                "Single-use recovery code consumed"));
        return consumed;
    }

    private void requireReady() {
        if (!enabled) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Authenticator storage is not enabled until schema reconciliation is approved.");
    }
    private void requireRecentPassword(long userId, String currentPassword) {
        var user = users.findByIdForUpdate(userId).orElseThrow();
        if (currentPassword == null || currentPassword.isBlank() || !passwordEncoder.matches(currentPassword, user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Current password is required for this security change.");
        }
    }
    private void audit(String email, AuthSecurityAuditLogger.EventType event, String details) {
        if (auditLogger != null) auditLogger.logSecurityEvent(event, email, AuthSecurityAuditLogger.Outcome.SUCCESS, details, null);
    }
    private void invalidateSessions(long userId, String reason) {
        refreshTokenService.revokeAllUserTokens(userId, reason);
        users.incrementCredentialVersion(userId);
        if (deviceTrustService != null) deviceTrustService.revokeAllForUser(userId);
    }
    private byte[] encrypt(byte[] clear) {
        try {
            byte[] key = decodeKey(encryptionKey, "TOTP encryption");
            byte[] iv = new byte[12]; random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
            cipher.updateAAD(keyId.getBytes(StandardCharsets.UTF_8));
            byte[] body = cipher.doFinal(clear);
            byte[] result = new byte[iv.length + body.length];
            System.arraycopy(iv, 0, result, 0, iv.length); System.arraycopy(body, 0, result, iv.length, body.length);
            java.util.Arrays.fill(key, (byte) 0); return result;
        } catch (Exception ex) { throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Authenticator key is unavailable."); }
    }
    private byte[] decrypt(byte[] ciphertext) {
        try {
            byte[] key = decodeKey(encryptionKey, "TOTP encryption");
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, ciphertext, 0, 12));
            cipher.updateAAD(keyId.getBytes(StandardCharsets.UTF_8));
            byte[] clear = cipher.doFinal(ciphertext, 12, ciphertext.length - 12);
            java.util.Arrays.fill(key, (byte) 0); return clear;
        } catch (Exception ex) { throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Authenticator key is unavailable."); }
    }
    private byte[] hashRecovery(String code) {
        try {
            byte[] key = decodeKey(recoveryKey, "recovery code hashing");
            Mac mac = Mac.getInstance("HmacSHA256"); mac.init(new SecretKeySpec(key, "HmacSHA256"));
            byte[] result = mac.doFinal(code.replace("-", "").trim().getBytes(StandardCharsets.US_ASCII));
            java.util.Arrays.fill(key, (byte) 0); return result;
        } catch (Exception ex) { throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Recovery-code key is unavailable."); }
    }
    private byte[] decodeKey(String value, String purpose) {
        try { byte[] key = Base64.getDecoder().decode(value); if (key.length != 32) throw new IllegalArgumentException(); return key; }
        catch (Exception ex) { throw new IllegalStateException("A 32-byte Base64 " + purpose + " key is required."); }
    }
    private record TotpRow(String ref, byte[] secretCiphertext, Instant createdAt, long lastCounter) {
        TotpRow(String ref, byte[] secretCiphertext, Instant createdAt) { this(ref, secretCiphertext, createdAt, -1); }
    }
}
