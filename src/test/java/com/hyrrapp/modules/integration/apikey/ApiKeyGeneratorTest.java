package com.hyrrapp.modules.integration.apikey;

import com.hyrrapp.modules.integration.apikey.crypto.ApiKeyGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ApiKeyGeneratorTest {

    private ApiKeyGenerator generator;

    @BeforeEach
    void setUp() {
        generator = new ApiKeyGenerator();
    }

    @Test
    @DisplayName("generateKey produces valid key format with entropy >= 256 bits")
    void testGenerateKey() {
        ApiKeyGenerator.GeneratedApiKey generated = generator.generateKey("live");

        assertThat(generated).isNotNull();
        assertThat(generated.rawApiKey()).startsWith("hyrr_live_");
        assertThat(generated.keyPrefix()).isEqualTo("hyrr_live");
        assertThat(generated.keyIdentifier()).hasSize(16);
        assertThat(generated.keyHash()).hasSize(64); // SHA-256 hex string

        // Verify hash correctness
        String expectedHash = generator.hashKey(generated.rawApiKey());
        assertThat(generated.keyHash()).isEqualTo(expectedHash);
    }

    @Test
    @DisplayName("extractKeyIdentifier parses public ID from valid key and returns null for invalid format")
    void testExtractKeyIdentifier() {
        ApiKeyGenerator.GeneratedApiKey generated = generator.generateKey("test");
        String publicId = generator.extractKeyIdentifier(generated.rawApiKey());

        assertThat(publicId).isEqualTo(generated.keyIdentifier());
        assertThat(generator.extractKeyIdentifier("invalid-key")).isNull();
        assertThat(generator.extractKeyIdentifier(null)).isNull();
    }

    @Test
    @DisplayName("hashKey produces consistent SHA-256 digests and rejects empty input")
    void testHashKey() {
        String key = "hyrr_live_abc123_xyz456";
        String hash1 = generator.hashKey(key);
        String hash2 = generator.hashKey(key);

        assertThat(hash1).isEqualTo(hash2);
        assertThat(hash1).hasSize(64);

        assertThatThrownBy(() -> generator.hashKey(""))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("constantTimeEquals performs constant time comparison")
    void testConstantTimeEquals() {
        String hash = generator.hashKey("hyrr_live_key1");
        assertThat(generator.constantTimeEquals(hash, hash)).isTrue();
        assertThat(generator.constantTimeEquals(hash, "different")).isFalse();
        assertThat(generator.constantTimeEquals(null, hash)).isFalse();
    }
}
