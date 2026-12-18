package com.hyrrapp.identity.service;

import com.hyrrapp.common.exception.BadRequestException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;

@Component
public class IdentityOAuthStateStore {
    private static final String PREFIX = "hirr:auth:oauth_state:";
    private static final Duration TTL = Duration.ofMinutes(5);
    private static final DefaultRedisScript<String> CONSUME_MATCHING_STATE = new DefaultRedisScript<>("""
            local value = redis.call('GET', KEYS[1])
            if not value then return nil end
            local storedProvider, verifier, storedBinding, nonce, intent, userId = string.match(value, '^([^:]+):([^:]+):([^:]+):([^:]+):([^:]+):([^:]+)$')
            if not storedProvider or storedProvider ~= ARGV[1] or storedBinding ~= ARGV[2] then return nil end
            redis.call('DEL', KEYS[1])
            return verifier .. ':' .. nonce .. ':' .. intent .. ':' .. userId
            """, String.class);
    private final StringRedisTemplate redis;
    private final SecureRandom random = new SecureRandom();
    @Value("${app.redis.enabled:true}") private boolean enabled;

    public IdentityOAuthStateStore(StringRedisTemplate redis) { this.redis = redis; }

    public String verifier() { return random(32); }

    public String challenge(String verifier) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest(verifier));
    }

    public String create(String provider, String verifier, String browserBinding) {
        return createTransaction(provider, verifier, browserBinding).state();
    }

    public OAuthTransaction createTransaction(String provider, String verifier, String browserBinding) {
        return createTransaction(provider, verifier, browserBinding, "LOGIN", null);
    }

    public OAuthTransaction createTransaction(String provider, String verifier, String browserBinding,
                                               String intent, Long userId) {
        if (provider == null || verifier == null || browserBinding == null || browserBinding.isBlank())
            throw new BadRequestException("OAuth browser binding is required");
        String normalizedIntent = intent == null ? "" : intent.trim().toUpperCase(java.util.Locale.ROOT);
        if (!normalizedIntent.equals("LOGIN") && !normalizedIntent.equals("LINK"))
            throw new BadRequestException("OAuth intent is invalid");
        if (normalizedIntent.equals("LINK") != (userId != null))
            throw new BadRequestException("OAuth link intent requires an authenticated user");
        requireRedis();
        String state = random(32);
        String nonce = random(32);
        try {
            Boolean stored = redis.opsForValue().setIfAbsent(PREFIX + state,
                    provider.toUpperCase(java.util.Locale.ROOT) + ":" + verifier + ":" + digestText(browserBinding)
                            + ":" + nonce + ":" + normalizedIntent + ":" + (userId == null ? "-" : userId), TTL);
            if (!Boolean.TRUE.equals(stored)) throw new BadRequestException("OAuth transaction could not be initialized");
            return new OAuthTransaction(state, nonce);
        } catch (BadRequestException ex) { throw ex; }
        catch (RuntimeException ex) { throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "OAuth transaction storage is unavailable", ex); }
    }

    public String consume(String state, String provider, String browserBinding) {
        return consumeTransaction(state, provider, browserBinding).verifier();
    }

    public ConsumedTransaction consumeTransaction(String state, String provider, String browserBinding) {
        if (state == null || state.isBlank() || browserBinding == null || browserBinding.isBlank())
            throw new BadRequestException("OAuth state or browser binding is missing");
        if (provider == null || provider.isBlank()) throw new BadRequestException("OAuth provider is missing");
        requireRedis();
        String verifier;
        try {
            verifier = redis.execute(CONSUME_MATCHING_STATE, java.util.List.of(PREFIX + state),
                    provider.toUpperCase(java.util.Locale.ROOT), digestText(browserBinding));
        }
        catch (RuntimeException ex) { throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "OAuth transaction storage is unavailable", ex); }
        if (verifier == null) throw new BadRequestException("OAuth state or browser binding is invalid, expired, or already consumed");
        String[] parts = verifier.split(":", 4);
        if (parts.length != 4 || !parts[2].matches("LOGIN|LINK")) throw new BadRequestException("OAuth state is invalid");
        Long userId;
        try { userId = "-".equals(parts[3]) ? null : Long.valueOf(parts[3]); }
        catch (NumberFormatException ex) { throw new BadRequestException("OAuth state is invalid"); }
        if ("LINK".equals(parts[2]) != (userId != null)) throw new BadRequestException("OAuth state is invalid");
        return new ConsumedTransaction(parts[0], parts[1], parts[2], userId);
    }

    public record OAuthTransaction(String state, String nonce) {}
    public record ConsumedTransaction(String verifier, String nonce, String intent, Long userId) {
        public ConsumedTransaction(String verifier, String nonce) { this(verifier, nonce, "LOGIN", null); }
    }

    private String random(int bytes) { byte[] raw = new byte[bytes]; random.nextBytes(raw); return Base64.getUrlEncoder().withoutPadding().encodeToString(raw); }
    private void requireRedis() {
        if (!enabled || redis == null) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "OAuth transaction storage is unavailable");
    }
    private String digestText(String value) { return Base64.getUrlEncoder().withoutPadding().encodeToString(digest(value)); }
    private byte[] digest(String value) {
        try { return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)); }
        catch (Exception ex) { throw new IllegalStateException("SHA-256 is unavailable", ex); }
    }
}
