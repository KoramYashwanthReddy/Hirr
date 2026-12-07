package com.hyrrapp.interview.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class InterviewJwtTokenProviderTest {
    private static final String SECRET = "interview-test-signing-secret-with-at-least-32-bytes-123";
    private final InterviewJwtTokenProvider provider = new InterviewJwtTokenProvider(SECRET, "hyrrapp", "hyrrapp-api");
    private final SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));

    @Test
    void issuedTokenHasBoundedUserContract() {
        String token = provider.generateToken(42L, "user@example.test", "INTERVIEWER", 7L, 9L);
        assertTrue(provider.validateToken(token));
        var claims = provider.getClaims(token);
        assertEquals("USER", claims.get("typ", String.class));
        assertEquals("hyrrapp", claims.getIssuer());
        assertTrue(claims.getAudience().contains("hyrrapp-api"));
        assertEquals(42L, provider.getUserId(token));
        assertEquals(7L, provider.getCompanyId(token));
        assertTrue(claims.getExpiration().getTime() - claims.getIssuedAt().getTime() <= 900_000L);
        assertDoesNotThrow(() -> UUID.fromString(claims.getId()));
    }

    @Test
    void rejectsWeakSigningKeys() {
        assertThrows(IllegalStateException.class,
                () -> new InterviewJwtTokenProvider("weak", "hyrrapp", "hyrrapp-api"));
    }

    @Test
    void rejectsOtherPurposeAudienceAndUnboundedLifetime() {
        assertFalse(provider.validateToken(signed("SERVICE", "hyrrapp-api", 60_000)));
        assertFalse(provider.validateToken(signed("USER", "another-service", 60_000)));
        assertFalse(provider.validateToken(signed("USER", "hyrrapp-api", 86_400_000)));
    }

    @Test
    void rejectsTokenWithoutMandatoryClaims() {
        Date now = new Date();
        String token = Jwts.builder().subject("user@example.test").issuer("hyrrapp")
                .audience().add("hyrrapp-api").and().issuedAt(now)
                .expiration(new Date(now.getTime() + 60_000)).signWith(key).compact();
        assertFalse(provider.validateToken(token));
        assertThrows(IllegalArgumentException.class, () -> provider.getClaims(token));
    }

    private String signed(String purpose, String audience, long lifetimeMs) {
        Date now = new Date();
        return Jwts.builder().id(UUID.randomUUID().toString())
                .subject("user@example.test").issuer("hyrrapp")
                .audience().add(audience).and()
                .claim("typ", purpose).claim("userId", 42L)
                .claim("credentialVersion", 0L).claim("role", "INTERVIEWER")
                .issuedAt(now).expiration(new Date(now.getTime() + lifetimeMs))
                .signWith(key).compact();
    }
}
