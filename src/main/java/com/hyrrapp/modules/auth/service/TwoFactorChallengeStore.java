package com.hyrrapp.modules.auth.service;

import java.util.Optional;

public interface TwoFactorChallengeStore {

    record Challenge(Long userId, long credentialVersion) {}

    boolean store(String tempToken, Long userId, long credentialVersion, long ttlSeconds);

    Optional<Challenge> find(String tempToken);

    /** Atomically reads and consumes a challenge. Redis implementations must use GETDEL. */
    default Optional<Challenge> consume(String tempToken) {
        Optional<Challenge> challenge = find(tempToken);
        challenge.ifPresent(value -> remove(tempToken));
        return challenge;
    }

    void remove(String tempToken);
}
