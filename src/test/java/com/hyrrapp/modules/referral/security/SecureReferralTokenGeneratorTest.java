package com.hyrrapp.modules.referral.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 13: Secure Referral Token Generator Tests")
class SecureReferralTokenGeneratorTest {

    private SecureReferralTokenGenerator generator;

    @BeforeEach
    void setUp() {
        generator = new SecureReferralTokenGenerator();
    }

    @Test
    @DisplayName("Generated token meets cryptographic entropy requirements (192 bits >= 128 bits)")
    void testTokenMeetsEntropyRequirements() {
        SecureTokenGenerationResult result = generator.generateToken();

        assertNotNull(result);
        assertNotNull(result.getTokenValue());
        assertTrue(result.getTokenValue().startsWith("ref_"), "Token must start with ref_ prefix");
        assertEquals(36, result.getTokenValue().length(), "Token length must be exactly 36 chars (ref_ + 32 base64url chars)");
        assertEquals(192, result.getEntropyBits(), "Entropy must be 192 bits");
        assertEquals("v1", result.getFormatVersion(), "Format version must be v1");
        assertTrue(result.getEntropyBits() >= 128, "Entropy must be at least 128 bits");
    }

    @Test
    @DisplayName("Generated token is URL-safe with no reserved or padding characters")
    void testTokenIsUrlSafe() {
        for (int i = 0; i < 50; i++) {
            SecureTokenGenerationResult result = generator.generateToken();
            String token = result.getTokenValue();

            assertTrue(token.matches("^ref_[A-Za-z0-9_-]{32}$"), "Token must match URL-safe regex ^ref_[A-Za-z0-9_-]{32}$");
            assertFalse(token.contains("+"), "Token must not contain +");
            assertFalse(token.contains("/"), "Token must not contain /");
            assertFalse(token.contains("="), "Token must not contain = padding");
            assertFalse(token.contains("?"), "Token must not contain ?");
            assertFalse(token.contains("&"), "Token must not contain &");
        }
    }

    @Test
    @DisplayName("1,000 sequentially generated tokens have zero collisions")
    void testNoCollisionsInSample() {
        Set<String> generatedTokens = new HashSet<>();
        int count = 1000;

        for (int i = 0; i < count; i++) {
            SecureTokenGenerationResult result = generator.generateToken();
            assertTrue(generatedTokens.add(result.getTokenValue()), "Token collision detected at iteration " + i);
        }

        assertEquals(count, generatedTokens.size(), "All 1,000 generated tokens must be distinct");
    }

    @Test
    @DisplayName("Token format validation accepts valid tokens and rejects malformed inputs")
    void testIsValidTokenFormat() {
        assertTrue(generator.isValidTokenFormat("ref_AbCdEfGhIjKlMnOpQrStUvWxYz012345"));
        assertTrue(generator.isValidTokenFormat("ref_0123456789-_ABCDEFGHIJKLMNOPQRST"));

        assertFalse(generator.isValidTokenFormat(null), "Null token must be invalid");
        assertFalse(generator.isValidTokenFormat(""), "Empty token must be invalid");
        assertFalse(generator.isValidTokenFormat("   "), "Whitespace token must be invalid");
        assertFalse(generator.isValidTokenFormat("tok_AbCdEfGhIjKlMnOpQrStUvWxYz012345"), "Non-ref prefix must be invalid");
        assertFalse(generator.isValidTokenFormat("ref_short"), "Too short token must be invalid");
        assertFalse(generator.isValidTokenFormat("ref_" + "A".repeat(65)), "Too long token (>64 chars) must be invalid");
        assertFalse(generator.isValidTokenFormat("ref_AbCdEfGhIjKlMnOpQrStUvWxYz01234+"), "Illegal character (+) must be rejected");
        assertFalse(generator.isValidTokenFormat("ref_AbCdEfGhIjKlMnOpQrStUvWxYz01234/"), "Illegal character (/) must be rejected");
        assertFalse(generator.isValidTokenFormat("ref_AbCdEfGhIjKlMnOpQrStUvWxYz01234="), "Padding character (=) must be rejected");
    }

    @Test
    @DisplayName("Token masking conceals middle secret entropy while preserving diagnostic prefix/suffix")
    void testMaskToken() {
        String token = "ref_AbCdEfGhIjKlMnOpQrStUvWxYz012345";
        String masked = generator.maskToken(token);

        assertEquals("ref_AbCd...345", masked);
        assertFalse(masked.contains("EfGhIjKlMnOpQrStUvWxYz01"), "Masked token must not reveal middle entropy");

        assertEquals("ref_***", generator.maskToken(null));
        assertEquals("ref_***", generator.maskToken("ref_short"));
    }
}
