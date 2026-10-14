package com.hyrrapp.modules.integration.oauth;

import com.hyrrapp.modules.integration.oauth.crypto.OAuthPkceHelper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OAuthPkceHelperTest {

    private OAuthPkceHelper pkceHelper;

    @BeforeEach
    void setUp() {
        pkceHelper = new OAuthPkceHelper();
    }

    @Test
    @DisplayName("generateCodeVerifier should produce high-entropy URL-safe Base64 string of 43 characters")
    void testGenerateCodeVerifier() {
        String verifier = pkceHelper.generateCodeVerifier();
        assertThat(verifier).isNotBlank();
        assertThat(verifier.length()).isEqualTo(43);
        assertThat(verifier).doesNotContain("+", "/", "=");
    }

    @Test
    @DisplayName("generateCodeChallenge should compute S256 hash correctly per RFC 7636")
    void testS256CodeChallengeComputation() throws Exception {
        String verifier = pkceHelper.generateCodeVerifier();
        String challenge = pkceHelper.generateCodeChallenge(verifier);

        // Verify that challenge matches Base64URL-encoded SHA-256 of the verifier
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] expectedHash = md.digest(verifier.getBytes(StandardCharsets.US_ASCII));
        String expectedChallenge = Base64.getUrlEncoder().withoutPadding().encodeToString(expectedHash);

        assertThat(challenge).isEqualTo(expectedChallenge);
        assertThat(challenge).doesNotContain("+", "/", "=");
    }

    @Test
    @DisplayName("generateCodeChallenge should throw on null or blank input")
    void testBlankCodeVerifierThrows() {
        assertThatThrownBy(() -> pkceHelper.generateCodeChallenge(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> pkceHelper.generateCodeChallenge("   "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("generateState should generate 64-hex unpredictable single-use state tokens")
    void testGenerateStateUniqueness() {
        Set<String> states = new HashSet<>();
        for (int i = 0; i < 100; i++) {
            String state = pkceHelper.generateState();
            assertThat(state).hasSize(64);
            assertThat(states.add(state)).isTrue();
        }
    }

    @Test
    @DisplayName("generateNonce should generate 32-hex unpredictable OIDC nonces")
    void testGenerateNonce() {
        String nonce1 = pkceHelper.generateNonce();
        String nonce2 = pkceHelper.generateNonce();
        assertThat(nonce1).hasSize(32);
        assertThat(nonce2).hasSize(32);
        assertThat(nonce1).isNotEqualTo(nonce2);
    }
}
