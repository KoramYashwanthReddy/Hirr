package com.hyrrapp.modules.auth.service;

import com.hyrrapp.config.redis.RedisKeyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "false", matchIfMissing = true)
public class DevelopmentTwoFactorChallengeStore implements TwoFactorChallengeStore {

    private record StoredChallenge(Long userId, long credentialVersion, Instant expiresAt) {}

    private final RedisKeyService redisKeyService;
    private final Map<String, StoredChallenge> challenges = new ConcurrentHashMap<>();

    @org.springframework.beans.factory.annotation.Value("${hyrrapp.auth.authenticator-storage-enabled:false}")
    private boolean authenticatorStorage;

    @jakarta.annotation.PostConstruct
    void logDevelopmentStore() {
        if (authenticatorStorage) throw new IllegalStateException("Authenticator storage requires Redis challenges.");
        log.info("Redis is disabled; using process-local 2FA challenges for development only.");
    }

    @Override
    public boolean store(String tempToken, Long userId, long credentialVersion, long ttlSeconds) {
        challenges.put(key(tempToken), new StoredChallenge(userId, credentialVersion,
                Instant.now().plusSeconds(ttlSeconds)));
        return true;
    }

    @Override
    public Optional<TwoFactorChallengeStore.Challenge> find(String tempToken) {
        String key = key(tempToken);
        StoredChallenge challenge = challenges.get(key);
        if (challenge == null) return Optional.empty();
        if (Instant.now().isAfter(challenge.expiresAt())) {
            challenges.remove(key, challenge);
            return Optional.empty();
        }
        return Optional.of(new TwoFactorChallengeStore.Challenge(
                challenge.userId(), challenge.credentialVersion()));
    }

    @Override
    public synchronized Optional<TwoFactorChallengeStore.Challenge> consume(String tempToken) {
        String key = key(tempToken);
        StoredChallenge challenge = challenges.remove(key);
        if (challenge == null || Instant.now().isAfter(challenge.expiresAt())) return Optional.empty();
        return Optional.of(new TwoFactorChallengeStore.Challenge(challenge.userId(), challenge.credentialVersion()));
    }

    @Override
    public void remove(String tempToken) {
        challenges.remove(key(tempToken));
    }

    private String key(String tempToken) {
        return redisKeyService.getTwoFactorChallengeKey(tempToken);
    }
}
