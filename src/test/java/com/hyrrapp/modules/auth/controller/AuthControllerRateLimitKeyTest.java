package com.hyrrapp.modules.auth.controller;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AuthControllerRateLimitKeyTest {

    private static final String SERVER_SECRET = "test-server-secret-with-sufficient-entropy";

    @Test
    void rateLimitKeyIsStableForNormalizedIdentifierAndOpaque() {
        String normalized = AuthController.hashRateLimitIdentifier(
                " User@Example.com ", SERVER_SECRET, "login");
        String canonical = AuthController.hashRateLimitIdentifier(
                "user@example.com", SERVER_SECRET, "login");

        assertThat(normalized).isEqualTo(canonical).hasSize(64);
        assertThat(normalized).doesNotContain("user@example.com");
    }

    @Test
    void rateLimitKeyCannotBeRecomputedWithoutServerSecretOrAcrossPurposes() {
        String loginKey = AuthController.hashRateLimitIdentifier(
                "user@example.com", SERVER_SECRET, "login");
        String recoveryKey = AuthController.hashRateLimitIdentifier(
                "user@example.com", SERVER_SECRET, "recovery");
        String differentSecretKey = AuthController.hashRateLimitIdentifier(
                "user@example.com", "different-server-secret", "login");

        assertThat(loginKey).isNotEqualTo(recoveryKey).isNotEqualTo(differentSecretKey);
        assertThatThrownBy(() -> AuthController.hashRateLimitIdentifier(
                "user@example.com", " ", "login"))
                .isInstanceOf(IllegalStateException.class);
    }
}
