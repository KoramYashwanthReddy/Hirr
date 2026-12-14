package com.hyrrapp.modules.auth.service.impl;

import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.common.exception.ServiceUnavailableException;
import com.hyrrapp.config.redis.RedisProperties;
import com.hyrrapp.modules.auth.entity.OAuthProvider;
import com.hyrrapp.modules.auth.service.OAuthStateService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;

@Service
public class OAuthStateServiceImpl implements OAuthStateService {
    private static final Duration STATE_TTL = Duration.ofMinutes(5);
    private static final String PREFIX = "hirr:auth:oauth_state:";
    private final SecureRandom random = new SecureRandom();
    private final StringRedisTemplate redis;
    private final boolean enabled;

    @Autowired
    public OAuthStateServiceImpl(ObjectProvider<StringRedisTemplate> redisProvider,
                                 RedisProperties properties,
                                 @Value("${app.redis.enabled:true}") boolean enabled) {
        this.redis = redisProvider.getIfAvailable();
        this.enabled = enabled && properties.isEnabled();
    }

    /** Direct Redis injection for tests and non-Spring callers. */
    public OAuthStateServiceImpl(StringRedisTemplate redis) {
        this.redis = redis;
        this.enabled = true;
    }

    private StringRedisTemplate requireRedis() {
        if (!enabled || redis == null) throw new ServiceUnavailableException("OAuth transaction storage is unavailable");
        return redis;
    }

    @Override
    public String generateState(OAuthProvider provider, String verifier) {
        throw new BusinessException("OAuth browser binding is required");
    }

    @Override
    public String generateState(OAuthProvider provider, String verifier, String browserBinding) {
        if (provider == null || verifier == null || verifier.isBlank())
            throw new BusinessException("OAuth transaction could not be initialized");
        if (browserBinding == null || browserBinding.isBlank())
            throw new BusinessException("OAuth browser binding is required");
        String state = randomUrlSafe(32);
        String value = provider.name() + ":" + verifier + ":" + sha256(browserBinding);
        try {
            Boolean stored = requireRedis().opsForValue().setIfAbsent(PREFIX + state, value, STATE_TTL);
            if (!Boolean.TRUE.equals(stored)) throw new BusinessException("OAuth transaction could not be initialized");
        } catch (BusinessException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            throw new ServiceUnavailableException("OAuth transaction storage is unavailable", ex);
        }
        return state;
    }

    @Override
    public String generateCodeVerifier() {
        return randomUrlSafe(32);
    }

    @Override
    public String generateCodeChallenge(String verifier) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest(verifier));
    }

    @Override
    public String validateAndConsumeState(String state, OAuthProvider provider) {
        throw new BusinessException("OAuth browser binding is required");
    }

    @Override
    public String validateAndConsumeState(String state, OAuthProvider provider, String browserBinding) {
        if (state == null || state.isBlank()) throw new BusinessException("OAuth state parameter is missing");
        if (browserBinding == null || browserBinding.isBlank()) throw new BusinessException("OAuth browser binding is missing or invalid");
        String value;
        try {
            value = requireRedis().opsForValue().getAndDelete(PREFIX + state.trim());
        } catch (BusinessException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            throw new ServiceUnavailableException("OAuth transaction storage is unavailable", ex);
        }
        if (value == null) throw new BusinessException("Invalid or already consumed OAuth state parameter");
        String[] parts = value.split(":", 3);
        if (parts.length != 3) throw new BusinessException("OAuth transaction is invalid or expired");
        if (provider == null || !parts[0].equals(provider.name()))
            throw new BusinessException("OAuth provider mismatch for state transaction");
        if (!MessageDigest.isEqual(parts[2].getBytes(StandardCharsets.US_ASCII),
                sha256(browserBinding).getBytes(StandardCharsets.US_ASCII)))
            throw new BusinessException("OAuth browser binding is invalid");
        return parts[1];
    }

    private String randomUrlSafe(int bytes) {
        byte[] data = new byte[bytes];
        random.nextBytes(data);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(data);
    }

    private byte[] digest(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }

    private String sha256(String value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest(value));
    }
}
