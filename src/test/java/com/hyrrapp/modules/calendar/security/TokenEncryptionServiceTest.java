package com.hyrrapp.modules.calendar.security;

import com.hyrrapp.modules.calendar.security.impl.TokenEncryptionServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TokenEncryptionServiceTest {

    private TokenEncryptionService tokenEncryptionService;

    @BeforeEach
    void setUp() {
        tokenEncryptionService = new TokenEncryptionServiceImpl("test-secret-key-12345678901234567890123456789012");
    }

    @Test
    @DisplayName("TokenEncryptionService: should encrypt and decrypt token back to original value")
    void testEncryptDecryptSuccess() {
        String originalToken = "ya29.a0AfH6SMA-test-access-token-string-12345";
        String cipherText = tokenEncryptionService.encrypt(originalToken);

        assertThat(cipherText).isNotNull();
        assertThat(cipherText).isNotEqualTo(originalToken);

        String decryptedToken = tokenEncryptionService.decrypt(cipherText);
        assertThat(decryptedToken).isEqualTo(originalToken);
    }

    @Test
    @DisplayName("TokenEncryptionService: should produce different cipherText for same input due to random IV")
    void testRandomIvProducesDifferentCipherTexts() {
        String token = "same-token-value";
        String cipher1 = tokenEncryptionService.encrypt(token);
        String cipher2 = tokenEncryptionService.encrypt(token);

        assertThat(cipher1).isNotEqualTo(cipher2);
        assertThat(tokenEncryptionService.decrypt(cipher1)).isEqualTo(token);
        assertThat(tokenEncryptionService.decrypt(cipher2)).isEqualTo(token);
    }

    @Test
    @DisplayName("TokenEncryptionService: should handle null and empty gracefully")
    void testNullAndEmpty() {
        assertThat(tokenEncryptionService.encrypt(null)).isNull();
        assertThat(tokenEncryptionService.encrypt("")).isEqualTo("");
        assertThat(tokenEncryptionService.decrypt(null)).isNull();
        assertThat(tokenEncryptionService.decrypt("")).isEqualTo("");
    }

    @Test
    @DisplayName("TokenEncryptionService: should throw when decrypting invalid or tampered cipherText")
    void testDecryptInvalidCipherText() {
        assertThatThrownBy(() -> tokenEncryptionService.decrypt("invalid-base64-content"))
                .isInstanceOf(Exception.class);
    }
}
