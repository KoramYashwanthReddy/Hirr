package com.hyrrapp.modules.screening.util;

import java.net.IDN;
import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic, privacy-conscious email address normalization and domain extraction utility (Module 22).
 * Follows RFC standards, preserves mailbox dots/plus-addressing (does not conflate separate identities),
 * and validates domain structure securely.
 */
public final class EmailNormalizationUtility {

    private static final int MAX_EMAIL_LENGTH = 254;
    private static final int MAX_DOMAIN_LENGTH = 253;

    // Standard RFC-compliant email validation regex
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[a-zA-Z0-9.!#$%&'*+/=?^_`{|}~-]+@([a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?(?:\\.[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?)+)$"
    );

    private static final Pattern DOMAIN_PATTERN = Pattern.compile(
            "^([a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?(?:\\.[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?)+)$"
    );

    private EmailNormalizationUtility() {
    }

    /**
     * Validates whether an email string satisfies standard RFC email syntax.
     */
    public static boolean isValidEmail(String email) {
        if (email == null) {
            return false;
        }
        String trimmed = email.trim();
        if (trimmed.length() > MAX_EMAIL_LENGTH || !trimmed.contains("@")) {
            return false;
        }
        return EMAIL_PATTERN.matcher(trimmed).matches();
    }

    /**
     * Normalizes an email address deterministically:
     * - Strips leading/trailing whitespace
     * - Performs Unicode NFC normalization
     * - Lowercases the domain part while preserving raw local-part case/characters
     *
     * @return Normalized email string, or null if input is null/blank
     */
    public static String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        String trimmed = Normalizer.normalize(email.trim(), Normalizer.Form.NFC);
        if (trimmed.length() > MAX_EMAIL_LENGTH) {
            return null;
        }

        int atIndex = trimmed.lastIndexOf('@');
        if (atIndex <= 0 || atIndex == trimmed.length() - 1) {
            return trimmed.toLowerCase(Locale.ROOT);
        }

        String localPart = trimmed.substring(0, atIndex);
        String rawDomain = trimmed.substring(atIndex + 1);
        String normalizedDomain = normalizeDomain(rawDomain);

        if (normalizedDomain == null) {
            return trimmed.toLowerCase(Locale.ROOT);
        }

        return localPart + "@" + normalizedDomain;
    }

    /**
     * Safely extracts and normalizes the domain from an email address or raw domain string.
     * Handles Internationalized Domain Names (IDN/Punycode) safely.
     *
     * @return Normalized lower-case ASCII domain string, or null if input is invalid or missing domain.
     */
    public static String extractDomain(String emailOrDomain) {
        if (emailOrDomain == null || emailOrDomain.isBlank()) {
            return null;
        }

        String trimmed = Normalizer.normalize(emailOrDomain.trim(), Normalizer.Form.NFC);
        if (trimmed.length() > MAX_EMAIL_LENGTH) {
            return null;
        }

        String candidateDomain;
        int atIndex = trimmed.lastIndexOf('@');
        if (atIndex >= 0) {
            if (atIndex == trimmed.length() - 1) {
                return null; // Missing domain part (e.g. "user@")
            }
            candidateDomain = trimmed.substring(atIndex + 1);
        } else {
            candidateDomain = trimmed;
        }

        return normalizeDomain(candidateDomain);
    }

    /**
     * Normalizes a raw domain string to ASCII lowercase representation.
     */
    public static String normalizeDomain(String rawDomain) {
        if (rawDomain == null || rawDomain.isBlank()) {
            return null;
        }

        String candidate = rawDomain.trim();
        if (candidate.length() > MAX_DOMAIN_LENGTH) {
            return null;
        }

        try {
            // Convert internationalized domain (IDN) to ASCII punycode lowercase if applicable
            String asciiDomain = IDN.toASCII(candidate, IDN.ALLOW_UNASSIGNED).toLowerCase(Locale.ROOT);
            if (!asciiDomain.contains(".") || !DOMAIN_PATTERN.matcher(asciiDomain).matches()) {
                return null;
            }
            return asciiDomain;
        } catch (Exception ex) {
            return null;
        }
    }
}

