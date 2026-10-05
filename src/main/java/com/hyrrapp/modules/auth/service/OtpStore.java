package com.hyrrapp.modules.auth.service;

import java.util.Optional;

public interface OtpStore {

    boolean storeOtp(String email, String code, long ttlSeconds);

    Optional<String> getOtp(String email);

    Long incrementAttempts(String email, long ttlSeconds);

    void removeOtp(String email);

    boolean setCooldown(String email, long cooldownSeconds);

    boolean isCoolingDown(String email);
}
