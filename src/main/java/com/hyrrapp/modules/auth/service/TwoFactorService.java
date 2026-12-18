package com.hyrrapp.modules.auth.service;

import com.hyrrapp.modules.auth.dto.AuthResponse;
import com.hyrrapp.modules.auth.dto.TwoFactorStatusResponse;
import jakarta.servlet.http.HttpServletRequest;

public interface TwoFactorService {
    com.hyrrapp.mfa.Passkeys.Ceremony beginPasskey(String tempToken, String origin);
    AuthResponse verifyPasskey(String tempToken, String origin, String id, tools.jackson.databind.JsonNode credential, HttpServletRequest request);

    /**
     * Initiates a 2FA session for the given email.
     * Generates a short-lived tempToken, stores the email mapping,
     * and fires the OTP email. Returns the tempToken.
     */
    String initiate(String email, long expectedCredentialVersion);
    String challengeMethod(long userId);

    /**
     * Verifies the OTP code for the given tempToken.
     * On success, issues a full JWT and returns a complete AuthResponse.
     * On failure, throws an exception.
     */
    AuthResponse verifyAndIssueToken(String tempToken, String code, HttpServletRequest request);

    AuthResponse verifyRecoveryAndIssueToken(String tempToken, String recoveryCode, HttpServletRequest request);

    /**
     * Re-sends the OTP for an existing pending 2FA session.
     */
    void resend(String tempToken);

    /**
     * Returns the 2FA status for the given user email.
     */
    TwoFactorStatusResponse getStatus(String email);

    /**
     * Enables 2FA for the given user.
     */
    TwoFactorStatusResponse enable(String email, String currentPassword);

    TwoFactorStatusResponse confirmEnable(String email, String code);

    /** Re-authenticates the user and sends a one-time code before disabling 2FA. */
    TwoFactorStatusResponse beginDisable(String email, String password);

    /** Consumes the one-time code and disables 2FA, revoking existing sessions. */
    TwoFactorStatusResponse confirmDisable(String email, String code);
}
