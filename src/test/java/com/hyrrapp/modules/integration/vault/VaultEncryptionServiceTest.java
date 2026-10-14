package com.hyrrapp.modules.integration.vault;

import com.hyrrapp.modules.integration.vault.crypto.EncryptedPayload;
import com.hyrrapp.modules.integration.vault.crypto.impl.VaultEncryptionServiceImpl;
import com.hyrrapp.modules.integration.vault.crypto.impl.VaultKeyManagerImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VaultEncryptionServiceTest {

    private VaultKeyManagerImpl keyManager;
    private VaultEncryptionServiceImpl encryptionService;

    @BeforeEach
    void setUp() {
        // 64-char hex key (256-bit)
        String masterKey = "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970";
        keyManager = new VaultKeyManagerImpl(masterKey, "v1", null);
        keyManager.init();
        encryptionService = new VaultEncryptionServiceImpl(keyManager);
    }

    @Test
    @DisplayName("Should successfully encrypt and decrypt with valid AAD context")
    void testEncryptAndDecryptSuccess() {
        String plainSecret = "xoxb-secret-slack-token-987654";
        String aad = "instanceKey:inst-123|provider:slack|scope:COMPANY";

        EncryptedPayload payload = encryptionService.encrypt(plainSecret, aad);

        assertThat(payload).isNotNull();
        assertThat(payload.cipherText()).isNotBlank();
        assertThat(payload.nonce()).isNotBlank();
        assertThat(payload.keyVersion()).isEqualTo("v1");
        assertThat(payload.algorithm()).isEqualTo("AES/GCM/NoPadding");

        // Decryption should restore original plaintext
        String decrypted = encryptionService.decrypt(payload, aad);
        assertThat(decrypted).isEqualTo(plainSecret);
    }

    @Test
    @DisplayName("Should generate different unpredictable nonces for identical plaintexts")
    void testUnpredictableNoncePerOperation() {
        String secret = "super-secret-api-key";
        String aad = "instanceKey:inst-123";

        EncryptedPayload payload1 = encryptionService.encrypt(secret, aad);
        EncryptedPayload payload2 = encryptionService.encrypt(secret, aad);

        assertThat(payload1.nonce()).isNotEqualTo(payload2.nonce());
        assertThat(payload1.cipherText()).isNotEqualTo(payload2.cipherText());
    }

    @Test
    @DisplayName("Should reject decryption if AAD context is tampered or swapped")
    void testTamperedAadFailsDecryption() {
        String secret = "harvest-ats-key-4321";
        String validAad = "instanceKey:inst-123|provider:greenhouse-ats|scope:COMPANY";
        String tamperedAad = "instanceKey:inst-999|provider:greenhouse-ats|scope:COMPANY";

        EncryptedPayload payload = encryptionService.encrypt(secret, validAad);

        assertThatThrownBy(() -> encryptionService.decrypt(payload, tamperedAad))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("tampered");
    }

    @Test
    @DisplayName("Should reject decryption if ciphertext authentication tag is corrupted")
    void testCorruptedCiphertextFails() {
        String secret = "openai-sk-proj-12345";
        String aad = "instanceKey:inst-openai";

        EncryptedPayload payload = encryptionService.encrypt(secret, aad);

        // Corrupt first byte of ciphertext
        String corruptedCipher = "A" + payload.cipherText().substring(1);
        EncryptedPayload corruptedPayload = new EncryptedPayload(corruptedCipher, payload.nonce(), payload.keyVersion(), payload.algorithm());

        assertThatThrownBy(() -> encryptionService.decrypt(corruptedPayload, aad))
                .isInstanceOf(SecurityException.class);
    }

    @Test
    @DisplayName("Should safely re-encrypt payload when migrating to new master key version")
    void testKeyRotationAndReEncryption() {
        String secret = "smtp-password-secure-123";
        String aad = "instanceKey:inst-smtp";

        EncryptedPayload v1Payload = encryptionService.encrypt(secret, aad);
        assertThat(v1Payload.keyVersion()).isEqualTo("v1");

        // Register v2 key in keyManager
        keyManager = new VaultKeyManagerImpl(
                "new-rotated-master-key-secret-2026",
                "v2",
                "v1:404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970"
        );
        keyManager.init();
        VaultEncryptionServiceImpl v2EncryptionService = new VaultEncryptionServiceImpl(keyManager);

        // Old payload can still be decrypted under v1
        String decryptedUnderV1 = v2EncryptionService.decrypt(v1Payload, aad);
        assertThat(decryptedUnderV1).isEqualTo(secret);

        // Re-encrypt under v2
        EncryptedPayload v2Payload = v2EncryptionService.reEncrypt(v1Payload, aad);
        assertThat(v2Payload.keyVersion()).isEqualTo("v2");
        assertThat(v2EncryptionService.decrypt(v2Payload, aad)).isEqualTo(secret);
    }
}
