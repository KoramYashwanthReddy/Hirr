package com.hyrrapp.modules.auth.security;

import com.hyrrapp.modules.auth.entity.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;

class JwtTokenProviderTest {

    private JwtTokenProvider jwtTokenProvider;

    private static final String TEST_SECRET = "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970337336763979244226452948404D6351";
    private static final long TEST_EXPIRATION = 3600000; // 1 hour

    @BeforeEach
    void setUp() {
        jwtTokenProvider = new JwtTokenProvider();
        ReflectionTestUtils.setField(jwtTokenProvider, "jwtSecret", TEST_SECRET);
        ReflectionTestUtils.setField(jwtTokenProvider, "expirationMs", TEST_EXPIRATION);
        jwtTokenProvider.init();
    }

    @Test
    @DisplayName("Should generate a valid JWT token from UserPrincipal")
    void testGenerateTokenFromUserDetails() {
        UserPrincipal principal = UserPrincipal.builder()
                .id(1L)
                .firstName("John")
                .lastName("Doe")
                .email("john.doe@example.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(Collections.emptyList())
                .build();

        String token = jwtTokenProvider.generateTokenFromUserDetails(principal);

        assertThat(token).isNotBlank();
        assertThat(jwtTokenProvider.validateToken(token)).isTrue();
        assertThat(jwtTokenProvider.getUsernameFromToken(token)).isEqualTo("john.doe@example.com");
    }

    @Test
    @DisplayName("Should return false for invalid or tampered JWT token")
    void testValidateInvalidToken() {
        String invalidToken = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.invalidpayload.invalidsignature";
        assertThat(jwtTokenProvider.validateToken(invalidToken)).isFalse();
    }

    @Test
    @DisplayName("Should return false for empty or null token")
    void testValidateEmptyToken() {
        assertThat(jwtTokenProvider.validateToken("")).isFalse();
    }

    @Test
    @DisplayName("Rejects weak signing secrets instead of padding them")
    void rejectsWeakSigningSecret() {
        JwtTokenProvider weakKeyProvider = new JwtTokenProvider();
        ReflectionTestUtils.setField(weakKeyProvider, "jwtSecret", "too-short");

        org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class, weakKeyProvider::init);
    }

    @Test
    @DisplayName("Should reject token when expired")
    void testExpiredToken() {
        JwtTokenProvider shortLivedProvider = new JwtTokenProvider();
        ReflectionTestUtils.setField(shortLivedProvider, "jwtSecret", TEST_SECRET);
        ReflectionTestUtils.setField(shortLivedProvider, "expirationMs", -1000L); // Expired immediately
        shortLivedProvider.init();

        UserPrincipal principal = UserPrincipal.builder()
                .id(1L)
                .firstName("John")
                .lastName("Doe")
                .email("john.doe@example.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(Collections.emptyList())
                .build();

        String expiredToken = shortLivedProvider.generateTokenFromUserDetails(principal);

        assertThat(shortLivedProvider.validateToken(expiredToken)).isFalse();
    }
}
