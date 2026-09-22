package com.hyrrapp.modules.auth.service;

import com.hyrrapp.modules.auth.dto.AuthResponse;
import com.hyrrapp.modules.auth.dto.TwoFactorStatusResponse;

public interface TwoFactorService {

    /**
     * Initiates a 2FA session for the given email.
     * Generates a short-lived tempToken, stores the email mapping,
     * and fires the OTP email. Returns the tempToken.
     */
    String initiate(String email);

    /**
     * Verifies the OTP code for the given tempToken.
     * On success, issues a full JWT and returns a complete AuthResponse.
     * On failure, throws an exception.
     */
    AuthResponse verifyAndIssueToken(String tempToken, String code);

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
    TwoFactorStatusResponse enable(String email);

    /**
     * Disables 2FA after verifying the user's current password.
     */
    TwoFactorStatusResponse disable(String email, String password);
}
