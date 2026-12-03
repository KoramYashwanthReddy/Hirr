package com.hyrrapp.modules.auth.service;

import java.util.Optional;

public interface TwoFactorChallengeStore {

    record Challenge(Long userId, long credentialVersion) {}

    boolean store(String tempToken, Long userId, long credentialVersion, long ttlSeconds);

    Optional<Challenge> find(String tempToken);

    void remove(String tempToken);
}
