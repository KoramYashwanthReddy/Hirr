package com.hyrrapp.modules.auth.service.impl;

import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.modules.auth.entity.OAuthProvider;
import com.hyrrapp.modules.auth.service.OAuthStateService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Slf4j
public class OAuthStateServiceImpl implements OAuthStateService {

    private final SecureRandom secureRandom = new SecureRandom();

    private static class StateEntry {
        final OAuthProvider provider;
        final String codeVerifier;
        final Instant expiresAt;

        StateEntry(OAuthProvider provider, String codeVerifier, Instant expiresAt) {
            this.provider = provider;
            this.codeVerifier = codeVerifier;
            this.expiresAt = expiresAt;
        }
    }

    public static final int MAX_STATE_ENTRIES = 10_000;

    private final Map<String, StateEntry> stateCache = new ConcurrentHashMap<>();

    @Scheduled(fixedDelay = 60000)
    public void cleanupExpiredStates() {
        Instant now = Instant.now();
        int initialSize = stateCache.size();
        stateCache.entrySet().removeIf(e -> now.isAfter(e.getValue().expiresAt));
        int removed = initialSize - stateCache.size();
        if (removed > 0) {
            log.debug("Cleaned up {} expired OAuth states", removed);
        }
    }

    public int getActiveStateCount() {
        return stateCache.size();
    }

    @Override
    public String generateState(OAuthProvider provider, String codeVerifier) {
        cleanupExpiredStates();
        if (stateCache.size() >= MAX_STATE_ENTRIES) {
            var it = stateCache.keySet().iterator();
            if (it.hasNext()) stateCache.remove(it.next());
        }

        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        String state = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        Instant expiresAt = Instant.now().plusSeconds(300); // 5 minutes validity
        stateCache.put(state, new StateEntry(provider, codeVerifier, expiresAt));
        return state;
    }

    @Override
    public String generateCodeVerifier() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    @Override
    public String generateCodeChallenge(String codeVerifier) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(codeVerifier.getBytes(StandardCharsets.US_ASCII));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to compute PKCE code challenge", ex);
        }
    }

    @Override
    public String validateAndConsumeState(String state, OAuthProvider expectedProvider) {
        if (state == null || state.isBlank()) {
            throw new BusinessException("OAuth state parameter is missing");
        }

        StateEntry entry = stateCache.remove(state.trim());
        if (entry == null) {
            throw new BusinessException("Invalid or already consumed OAuth state parameter");
        }

        if (Instant.now().isAfter(entry.expiresAt)) {
            throw new BusinessException("OAuth state transaction has expired. Please try again.");
        }

        if (entry.provider != expectedProvider) {
            throw new BusinessException("OAuth provider mismatch for state transaction");
        }

        return entry.codeVerifier;
    }
}