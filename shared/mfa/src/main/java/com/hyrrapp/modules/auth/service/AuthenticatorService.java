package com.hyrrapp.modules.auth.service;

import java.util.List;

public interface AuthenticatorService {
    boolean isEnabled();
    TotpEnrollment beginTotp(long userId, String accountName, String displayName, String currentPassword);
    void confirmTotp(long userId, String code);
    boolean verifyTotpAndConsume(long userId, String code);
    void revokeAllTotpForUser(long userId);
    List<AuthenticatorSummary> list(long userId);
    void revoke(long userId, String credentialRef, String currentPassword);
    List<String> regenerateRecoveryCodes(long userId, String currentPassword);
    boolean consumeRecoveryCode(long userId, String code);
    /** Administrator-approved recovery: revoke all factors/devices/sessions and require re-enrollment. */
    void recoverLostFactor(long userId, String approvalId);

    record TotpEnrollment(String credentialRef, String secret, String provisioningUri) { }
    record AuthenticatorSummary(String credentialRef, String factorType, String displayName, String status,
                                java.time.Instant createdAt, java.time.Instant lastUsedAt) { }
}
