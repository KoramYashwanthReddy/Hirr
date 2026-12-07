package com.hyrrapp.modules.auth.service.impl;

import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.config.redis.RedisProperties;
import com.hyrrapp.modules.auth.entity.OAuthProvider;
import com.hyrrapp.modules.auth.service.OAuthStateService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Slf4j
public class OAuthStateServiceImpl implements OAuthStateService {

    private static final Duration STATE_TTL = Duration.ofMinutes(5);
    private static final String REDIS_KEY_PREFIX = "hirr:auth:oauth:state:";
    private static final RedisScript<String> CONSUME_STATE_SCRIPT = new DefaultRedisScript<>(
            "local value = redis.call('GET', KEYS[1]) " +
            "if not value then return 'NOT_FOUND' end " +
            "local provider, verifier, binding, expires = string.match(value, '^([^:]+):([^:]+):([^:]+):([^:]+)$') " +
            "if not provider or provider ~= ARGV[2] then return 'PROVIDER_MISMATCH' end " +
            "if not binding or binding ~= ARGV[1] then return 'BINDING_MISMATCH' end " +
            "redis.call('DEL', KEYS[1]) " +
            "return value", String.class);

    private final SecureRandom secureRandom = new SecureRandom();
    private final StringRedisTemplate redisTemplate;
    private final RedisProperties redisProperties;
    private final boolean appRedisEnabled;

    private static class StateEntry {
        final OAuthProvider provider;
        final String codeVerifier;
        final String browserBindingHash;
        final Instant expiresAt;

        StateEntry(OAuthProvider provider, String codeVerifier, String browserBindingHash, Instant expiresAt) {
            this.provider = provider;
            this.codeVerifier = codeVerifier;
            this.browserBindingHash = browserBindingHash;
            this.expiresAt = expiresAt;
        }

        StateEntry(OAuthProvider provider, String codeVerifier, Instant expiresAt) {
            this(provider, codeVerifier, null, expiresAt);
        }
    }

    public static final int MAX_STATE_ENTRIES = 10_000;

    private final Map<String, StateEntry> stateCache = new ConcurrentHashMap<>();

    @Autowired
    public OAuthStateServiceImpl(ObjectProvider<StringRedisTemplate> redisTemplateProvider,
                                 RedisProperties redisProperties,
                                 @Value("${app.redis.enabled:true}") boolean appRedisEnabled) {
        this.redisTemplate = redisTemplateProvider.getIfAvailable();
        this.redisProperties = redisProperties;
        this.appRedisEnabled = appRedisEnabled;
    }

    /** Local-only constructor retained for isolated unit/performance harnesses. */
    public OAuthStateServiceImpl() {
        this.redisTemplate = null;
        this.redisProperties = new RedisProperties();
        this.redisProperties.setEnabled(false);
        this.appRedisEnabled = false;
    }

    private boolean shouldUseRedis() {
        return appRedisEnabled && redisProperties.isEnabled();
    }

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
        throw new BusinessException("OAuth browser binding is required");
    }

    @Override
    public String generateState(OAuthProvider provider, String codeVerifier, String browserBinding) {
        return generateStateInternal(provider, codeVerifier, browserBinding);
    }

    private String generateStateInternal(OAuthProvider provider, String codeVerifier, String browserBinding) {
        if (provider == null || codeVerifier == null || codeVerifier.isBlank()) {
            throw new BusinessException("OAuth transaction could not be initialized");
        }
        if (browserBinding == null || browserBinding.isBlank()) {
            throw new BusinessException("OAuth browser binding is required");
        }
        cleanupExpiredStates();
        if (stateCache.size() >= MAX_STATE_ENTRIES) {
            var it = stateCache.keySet().iterator();
            if (it.hasNext()) stateCache.remove(it.next());
        }

        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        String state = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        Instant expiresAt = Instant.now().plus(STATE_TTL);
        String bindingHash = browserBinding == null || browserBinding.isBlank() ? null : sha256(browserBinding);
        if (shouldUseRedis()) {
            boolean storedInRedis = false;
            if (redisTemplate == null) {
                if (!redisProperties.isFallbackToMemory()) {
                    throw new BusinessException("OAuth transaction storage is unavailable");
                }
                log.warn("OAuth transaction storage Redis template unavailable; falling back to in-memory store");
            } else {
                try {
                    String key = redisKey(state);
                    Boolean stored = redisTemplate.opsForValue().setIfAbsent(
                            key, encode(provider, codeVerifier, bindingHash, expiresAt), STATE_TTL);
                    if (!Boolean.TRUE.equals(stored)) {
                        throw new BusinessException("OAuth transaction could not be initialized");
                    }
                    storedInRedis = true;
                } catch (BusinessException ex) {
                    throw ex;
                } catch (Exception ex) {
                    if (!redisProperties.isFallbackToMemory()) {
                        log.warn("OAuth transaction storage is unavailable; failureType={}", ex.getClass().getSimpleName());
                        throw new BusinessException("OAuth transaction storage is unavailable");
                    }
                    log.warn("OAuth transaction storage unavailable, falling back to in-memory store; failureType={}",
                            ex.getClass().getSimpleName());
                }
            }
            if (!storedInRedis) {
                stateCache.put(state, new StateEntry(provider, codeVerifier, bindingHash, expiresAt));
            }
        } else {
            stateCache.put(state, new StateEntry(provider, codeVerifier, bindingHash, expiresAt));
        }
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
        throw new BusinessException("OAuth browser binding is required");
    }

    @Override
    public String validateAndConsumeState(String state, OAuthProvider expectedProvider, String browserBinding) {
        if (state == null || state.isBlank()) {
            throw new BusinessException("OAuth state parameter is missing");
        }

        if (browserBinding == null || browserBinding.isBlank()) {
            throw new BusinessException("OAuth browser binding is missing or invalid");
        }

        StateEntry entry = null;
        boolean consumedFromRedis = false;
        if (shouldUseRedis()) {
            if (redisTemplate == null) {
                if (!redisProperties.isFallbackToMemory()) {
                    throw new BusinessException("OAuth transaction storage is unavailable");
                }
                log.warn("OAuth transaction storage Redis template unavailable; falling back to in-memory store");
                entry = stateCache.get(state.trim());
            } else {
                try {
                    String result = redisTemplate.execute(CONSUME_STATE_SCRIPT,
                            List.of(redisKey(state.trim())), sha256(browserBinding), expectedProvider.name());
                    if ("BINDING_MISMATCH".equals(result)) {
                        throw new BusinessException("OAuth browser binding is invalid");
                    }
                    if ("PROVIDER_MISMATCH".equals(result)) {
                        throw new BusinessException("OAuth provider mismatch for state transaction");
                    }
                    entry = result == null || "NOT_FOUND".equals(result) ? null : decode(result);
                    consumedFromRedis = true;
                } catch (Exception ex) {
                    if (ex instanceof BusinessException businessException) throw businessException;
                    if (!redisProperties.isFallbackToMemory()) {
                        log.warn("OAuth transaction storage is unavailable; failureType={}", ex.getClass().getSimpleName());
                        throw new BusinessException("OAuth transaction storage is unavailable");
                    }
                    log.warn("OAuth transaction storage unavailable, falling back to in-memory store; failureType={}",
                            ex.getClass().getSimpleName());
                    entry = stateCache.get(state.trim());
                }
            }
        } else {
            entry = stateCache.get(state.trim());
        }
        if (entry == null) {
            throw new BusinessException("Invalid or already consumed OAuth state parameter");
        }

        if (Instant.now().isAfter(entry.expiresAt)) {
            throw new BusinessException("OAuth state transaction has expired. Please try again.");
        }

        if (entry.provider != expectedProvider) {
            throw new BusinessException("OAuth provider mismatch for state transaction");
        }
        if (entry.browserBindingHash == null
                || !MessageDigest.isEqual(entry.browserBindingHash.getBytes(StandardCharsets.US_ASCII),
                sha256(browserBinding).getBytes(StandardCharsets.US_ASCII))) {
            throw new BusinessException("OAuth browser binding is invalid");
        }

        if (!consumedFromRedis && !stateCache.remove(state.trim(), entry)) {
            throw new BusinessException("Invalid or already consumed OAuth state parameter");
        }

        return entry.codeVerifier;
    }

    private String encode(OAuthProvider provider, String verifier, String bindingHash, Instant expiresAt) {
        return provider.name() + ":" + verifier + ":" + bindingHash + ":" + expiresAt.getEpochSecond();
    }

    private StateEntry decode(String value) {
        String[] parts = value.split(":", 4);
        try {
            if (parts.length != 4) throw new IllegalArgumentException("invalid state record");
            return new StateEntry(OAuthProvider.valueOf(parts[0]), parts[1], parts[2], Instant.ofEpochSecond(Long.parseLong(parts[3])));
        } catch (RuntimeException ex) {
            throw new BusinessException("OAuth transaction is invalid or expired");
        }
    }

    private String redisKey(String state) {
        return REDIS_KEY_PREFIX + sha256(state);
    }

    private String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }
}
