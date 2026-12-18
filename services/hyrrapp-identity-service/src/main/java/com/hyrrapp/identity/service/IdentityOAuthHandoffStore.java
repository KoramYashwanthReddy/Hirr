package com.hyrrapp.identity.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.identity.dto.AuthResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.List;

/** Short-lived one-time exchange for browser providers that POST callbacks to the backend. */
@Component
public class IdentityOAuthHandoffStore {
    private static final String PREFIX = "hirr:auth:oauth_handoff:";
    private static final Duration TTL = Duration.ofSeconds(45);
    private static final DefaultRedisScript<String> TAKE = new DefaultRedisScript<>("""
            local value = redis.call('GET', KEYS[1])
            if not value then return nil end
            redis.call('DEL', KEYS[1])
            return value
            """, String.class);
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final SecureRandom random = new SecureRandom();
    @Value("${app.redis.enabled:true}") private boolean enabled;

    public IdentityOAuthHandoffStore(StringRedisTemplate redis, ObjectMapper objectMapper) {
        this.redis = redis;
        this.objectMapper = objectMapper;
    }

    public String create(HandoffResult result) {
        requireAvailable();
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String handle = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        try {
            String payload = objectMapper.writeValueAsString(result);
            if (!Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(PREFIX + handle, payload, TTL)))
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "OAuth handoff could not be initialized");
            return handle;
        } catch (ResponseStatusException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "OAuth handoff storage is unavailable", ex);
        }
    }

    public HandoffResult consume(String handle) {
        requireAvailable();
        if (handle == null || !handle.matches("^[A-Za-z0-9_-]{43}$"))
            throw new BadRequestException("OAuth handoff is invalid or expired");
        try {
            String payload = redis.execute(TAKE, List.of(PREFIX + handle));
            if (payload == null) throw new BadRequestException("OAuth handoff is invalid, expired, or already consumed");
            return objectMapper.readValue(payload, HandoffResult.class);
        } catch (BadRequestException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "OAuth handoff storage is unavailable", ex);
        }
    }

    private void requireAvailable() {
        if (!enabled || redis == null)
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "OAuth handoff storage is unavailable");
    }

    public record HandoffResult(String intent, AuthResponse authentication, boolean linked) {}
}
