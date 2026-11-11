package com.hyrrapp.modules.screening.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 22: Email Normalization & Domain Extraction Tests")
class EmailNormalizationUtilityTest {

    @Test
    @DisplayName("1. Valid ordinary email address returns normalized lowercase domain")
    void normalizeEmail_validEmail() {
        String normalized = EmailNormalizationUtility.normalizeEmail("candidate@company.com");
        assertEquals("candidate@company.com", normalized);

        String domain = EmailNormalizationUtility.extractDomain("candidate@company.com");
        assertEquals("company.com", domain);
    }

    @Test
    @DisplayName("2. Uppercase domain is lowercased deterministically")
    void normalizeEmail_uppercaseDomain() {
        String normalized = EmailNormalizationUtility.normalizeEmail("Candidate@COMPANY.COM");
        assertEquals("Candidate@company.com", normalized);

        String domain = EmailNormalizationUtility.extractDomain("Candidate@COMPANY.COM");
        assertEquals("company.com", domain);
    }

    @Test
    @DisplayName("3. Leading and trailing whitespace is safely trimmed")
    void normalizeEmail_whitespaceTrimmed() {
        String normalized = EmailNormalizationUtility.normalizeEmail("   user.test@example.org   ");
        assertEquals("user.test@example.org", normalized);

        String domain = EmailNormalizationUtility.extractDomain("   example.org   ");
        assertEquals("example.org", domain);
    }

    @Test
    @DisplayName("4. Invalid email syntax is recognized safely")
    void isValidEmail_invalidSyntax() {
        assertFalse(EmailNormalizationUtility.isValidEmail("plainaddress"));
        assertFalse(EmailNormalizationUtility.isValidEmail("missing@domain"));
        assertFalse(EmailNormalizationUtility.isValidEmail("@missinglocal.com"));
        assertFalse(EmailNormalizationUtility.isValidEmail("user@.com"));
    }

    @Test
    @DisplayName("5. Missing domain returns null from extractDomain")
    void extractDomain_missingDomain() {
        assertNull(EmailNormalizationUtility.extractDomain("candidate@"));
        assertNull(EmailNormalizationUtility.extractDomain("   "));
        assertNull(EmailNormalizationUtility.extractDomain(null));
    }

    @Test
    @DisplayName("6. Malformed domain returns null")
    void extractDomain_malformedDomain() {
        assertNull(EmailNormalizationUtility.extractDomain("user@invalid..domain"));
        assertNull(EmailNormalizationUtility.extractDomain("not-a-domain"));
    }

    @Test
    @DisplayName("7. Unicode input normalized via NFC")
    void normalizeEmail_unicodeNfcNormalization() {
        // Unicode character with composed vs decomposed representation
        String unicodeEmail = "caf\u00e9@domain.com";
        String normalized = EmailNormalizationUtility.normalizeEmail(unicodeEmail);
        assertNotNull(normalized);
        assertEquals("café@domain.com", normalized);
    }

    @Test
    @DisplayName("8. Internationalized domain names (IDN) safely converted to ASCII punycode")
    void extractDomain_internationalizedDomain() {
        String idnEmail = "user@m\u00fcnchen.de";
        String domain = EmailNormalizationUtility.extractDomain(idnEmail);
        assertNotNull(domain);
        assertEquals("xn--mnchen-3ya.de", domain);
    }

    @Test
    @DisplayName("9. Plus-addressed email local-part is preserved without destructive stripping")
    void normalizeEmail_preservesPlusAddressing() {
        String email1 = "john.doe+referral123@domain.com";
        String email2 = "john.doe@domain.com";

        String norm1 = EmailNormalizationUtility.normalizeEmail(email1);
        String norm2 = EmailNormalizationUtility.normalizeEmail(email2);

        assertNotEquals(norm1, norm2, "Plus-addressing local-part must not be destructively stripped");
        assertEquals("domain.com", EmailNormalizationUtility.extractDomain(email1));
    }

    @Test
    @DisplayName("10. Provider-specific dotted address is preserved")
    void normalizeEmail_preservesDottedAddress() {
        String email1 = "j.o.h.n@gmail.com";
        String email2 = "john@gmail.com";

        String norm1 = EmailNormalizationUtility.normalizeEmail(email1);
        String norm2 = EmailNormalizationUtility.normalizeEmail(email2);

        assertNotEquals(norm1, norm2, "Dots in local-part must not be stripped without explicit account config");
    }

    @Test
    @DisplayName("11. Deterministic normalization produces idempotent results")
    void normalizeEmail_idempotent() {
        String original = "  User.Name@Domain.CO.UK  ";
        String firstPass = EmailNormalizationUtility.normalizeEmail(original);
        String secondPass = EmailNormalizationUtility.normalizeEmail(firstPass);

        assertEquals("User.Name@domain.co.uk", firstPass);
        assertEquals(firstPass, secondPass);
    }

    @Test
    @DisplayName("12. Safe rejection of oversized input exceeding RFC maximum")
    void normalizeEmail_oversizedInputRejected() {
        String longLocal = "a".repeat(260);
        String oversized = longLocal + "@example.com";

        assertFalse(EmailNormalizationUtility.isValidEmail(oversized));
        assertNull(EmailNormalizationUtility.normalizeEmail(oversized));
        assertNull(EmailNormalizationUtility.extractDomain(oversized));
    }
}

