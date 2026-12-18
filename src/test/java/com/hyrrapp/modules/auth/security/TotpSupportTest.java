package com.hyrrapp.modules.auth.security;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class TotpSupportTest {
    @Test
    void matchesRfc6238Sha1SixDigitVectorAndClockWindow() {
        byte[] secret = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);
        assertEquals("287082", TotpSupport.code(secret, 1)); // RFC 6238, t=59 seconds
        assertEquals(1, TotpSupport.matchingCounter(secret, "287082", 59));
        assertEquals(-1, TotpSupport.matchingCounter(secret, "287082", 180));
        assertEquals(-1, TotpSupport.matchingCounter(secret, "28x082", 59));
    }

    @Test
    void generatesRandomSecretAndProvisioningUriWithoutLeakingThroughLabels() {
        byte[] first = TotpSupport.newSecret();
        byte[] second = TotpSupport.newSecret();
        assertEquals(20, first.length);
        assertEquals(20, second.length);
        assertFalse(java.security.MessageDigest.isEqual(first, second));
        String secret = TotpSupport.base32(first);
        assertTrue(secret.matches("[A-Z2-7]+"));
        String uri = TotpSupport.provisioningUri("HirrApp", "person@example.test", secret);
        assertTrue(uri.startsWith("otpauth://totp/"));
        assertTrue(uri.contains("secret=" + secret));
        assertFalse(uri.contains("person@example.test"));
    }
}
