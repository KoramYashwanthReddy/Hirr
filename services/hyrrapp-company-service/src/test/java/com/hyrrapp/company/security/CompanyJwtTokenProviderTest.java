package com.hyrrapp.company.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CompanyJwtTokenProviderTest {

    private static final String SECRET = "company-service-jwt-test-secret-minimum-32-bytes-2026!";
    private static final String ISSUER = "hyrrapp";
    private static final String AUDIENCE = "hyrrapp-api";

    private final CompanyJwtTokenProvider provider = new CompanyJwtTokenProvider(SECRET, ISSUER, AUDIENCE, 30);
    private final SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));

    @Test
    void acceptsACompleteShortLivedUserToken() {
        assertThat(provider.validateToken(token("USER", UUID.randomUUID().toString(), 10 * 60 * 1000L))).isTrue();
    }

    @Test
    void rejectsTokenWithoutUserTokenType() {
        assertThat(provider.validateToken(token(null, UUID.randomUUID().toString(), 10 * 60 * 1000L))).isFalse();
    }

    @Test
    void rejectsTokenWithMissingTokenIdentifier() {
        assertThat(provider.validateToken(token("USER", null, 10 * 60 * 1000L))).isFalse();
    }

    @Test
    void rejectsTokenThatExceedsAccessTokenLifetime() {
        assertThat(provider.validateToken(token("USER", UUID.randomUUID().toString(), 16 * 60 * 1000L))).isFalse();
    }

    private String token(String type, String id, long lifetimeMs) {
        Date issuedAt = new Date();
        var builder = Jwts.builder()
                .subject("member@example.com")
                .issuer(ISSUER)
                .audience().add(AUDIENCE).and()
                .claim("userId", 42L)
                .claim("credentialVersion", 1)
                .claim("role", "USER")
                .issuedAt(issuedAt)
                .expiration(new Date(issuedAt.getTime() + lifetimeMs));
        if (type != null) {
            builder.claim("typ", type);
        }
        if (id != null) {
            builder.id(id);
        }
        return builder.signWith(key).compact();
    }
}
