package com.hyrrapp.modules.auth.service;

import java.util.Optional;

public interface OtpStore {

    boolean storeOtp(OtpPurpose purpose, String email, String code, long ttlSeconds);

    Optional<String> getOtp(OtpPurpose purpose, String email);

    Long incrementAttempts(OtpPurpose purpose, String email, long ttlSeconds);

    /** Atomically enforces the attempt limit and consumes the matching OTP once. */
    long verifyAndConsumeOtp(OtpPurpose purpose, String email, String submittedCode, long ttlSeconds, int maxAttempts);

    void removeOtp(OtpPurpose purpose, String email);

    boolean setCooldown(OtpPurpose purpose, String email, long cooldownSeconds);

    boolean isCoolingDown(OtpPurpose purpose, String email);

    /** Releases a cooldown reservation when issuing its OTP fails before delivery. */
    void clearCooldown(OtpPurpose purpose, String email);

    default boolean storeOtp(String email, String code, long ttlSeconds) {
        return storeOtp(OtpPurpose.EMAIL_VERIFICATION, email, code, ttlSeconds);
    }

    default Optional<String> getOtp(String email) {
        return getOtp(OtpPurpose.EMAIL_VERIFICATION, email);
    }

    default Long incrementAttempts(String email, long ttlSeconds) {
        return incrementAttempts(OtpPurpose.EMAIL_VERIFICATION, email, ttlSeconds);
    }

    default long verifyAndConsumeOtp(String email, String submittedCode, long ttlSeconds, int maxAttempts) {
        return verifyAndConsumeOtp(OtpPurpose.EMAIL_VERIFICATION, email, submittedCode, ttlSeconds, maxAttempts);
    }

    default void removeOtp(String email) {
        removeOtp(OtpPurpose.EMAIL_VERIFICATION, email);
    }

    default boolean setCooldown(String email, long cooldownSeconds) {
        return setCooldown(OtpPurpose.EMAIL_VERIFICATION, email, cooldownSeconds);
    }

    default boolean isCoolingDown(String email) {
        return isCoolingDown(OtpPurpose.EMAIL_VERIFICATION, email);
    }

    default void clearCooldown(String email) {
        clearCooldown(OtpPurpose.EMAIL_VERIFICATION, email);
    }
}
