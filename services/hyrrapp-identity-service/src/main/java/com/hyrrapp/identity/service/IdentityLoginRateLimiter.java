package com.hyrrapp.identity.service;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

/** Distributed service-side limiter. Identifiers are keyed hashes; Redis holds only bounded counters. */
@Component
public class IdentityLoginRateLimiter {
    private static final DefaultRedisScript<Long> INCREMENT_WITH_TTL = new DefaultRedisScript<>(
            "local n=redis.call('INCR',KEYS[1]); if n==1 then redis.call('EXPIRE',KEYS[1],ARGV[1]); end; return n",
            Long.class);
    private final StringRedisTemplate redis;
    private final String secret;

    public IdentityLoginRateLimiter(StringRedisTemplate redis,
                                    @Value("${hyrrapp.jwt.secret:${JWT_SECRET:}}") String secret) {
        this.redis = redis;
        this.secret = secret;
    }

    public void check(String identifier, HttpServletRequest request) {
        if (!StringUtils.hasText(secret)) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Authentication protection is temporarily unavailable.");
        }
        String ip = clientIp(request);
        try {
            if (increment("account", normalize(identifier), 60) > 10
                    || increment("network", ip, 60) > 60) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                        "Too many sign-in attempts. Please wait before trying again.");
            }
        } catch (ResponseStatusException expected) {
            throw expected;
        } catch (RuntimeException unavailable) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Authentication protection is temporarily unavailable.");
        }
    }

    private long increment(String type, String value, int ttl) {
        String key = "hirr:auth:identity:login:" + type + ":" + hmac(type + ":" + value);
        Long count = redis.execute(INCREMENT_WITH_TTL, List.of(key), Integer.toString(ttl));
        if (count == null) throw new IllegalStateException("Redis returned no rate-limit result");
        return count;
    }

    private static String clientIp(HttpServletRequest request) {
        if (request == null) return "unknown";
        String forwarded = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(forwarded)) {
            String first = forwarded.split(",", 2)[0].trim();
            if (first.length() <= 64 && first.matches("[0-9a-fA-F:.]+")) return first;
        }
        return request.getRemoteAddr() == null ? "unknown" : request.getRemoteAddr();
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private String hmac(String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.GeneralSecurityException impossible) {
            throw new IllegalStateException("HMAC-SHA-256 is unavailable", impossible);
        }
    }
}
