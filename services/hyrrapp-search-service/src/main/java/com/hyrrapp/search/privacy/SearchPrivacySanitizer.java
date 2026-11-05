package com.hyrrapp.search.privacy;

import java.util.regex.Pattern;

/**
 * Utility for masking personally identifiable information (PII), credentials,
 * and sensitive security parameters across logs, error messages, and query analytics.
 */
public final class SearchPrivacySanitizer {

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "[a-zA-Z0-9_+&*-]+(?:\\.[a-zA-Z0-9_+&*-]+)*@(?:[a-zA-Z0-9-]+\\.)+[a-zA-Z]{2,7}"
    );

    private static final Pattern PHONE_PATTERN = Pattern.compile(
            "(\\+?\\d{1,4}[\\s-]?)?\\(?\\d{3}\\)?[\\s.-]?\\d{3}[\\s.-]?\\d{4}"
    );

    private static final Pattern SSN_PATTERN = Pattern.compile(
            "\\b\\d{3}-\\d{2}-\\d{4}\\b"
    );

    private static final Pattern BEARER_PATTERN = Pattern.compile(
            "(?i)bearer\\s+[a-zA-Z0-9._~+/-]+=*"
    );

    private static final Pattern SECRET_KEY_PATTERN = Pattern.compile(
            "(?i)(password|passwd|secret|token|api[_-]?key|auth[_-]?token)\\s*[:=]\\s*([^\\s,;\"'&?@/]+)"
    );

    private SearchPrivacySanitizer() {}

    /**
     * Replaces sensitive substrings (emails, phone numbers, SSNs, JWT tokens, passwords) with safe placeholders.
     */
    public static String maskSensitiveText(String text) {
        if (text == null || text.isBlank()) {
            return text;
        }
        String sanitized = text;
        sanitized = BEARER_PATTERN.matcher(sanitized).replaceAll("Bearer [REDACTED_TOKEN]");
        sanitized = SSN_PATTERN.matcher(sanitized).replaceAll("[REDACTED_SSN]");
        sanitized = EMAIL_PATTERN.matcher(sanitized).replaceAll("[REDACTED_EMAIL]");
        sanitized = PHONE_PATTERN.matcher(sanitized).replaceAll("[REDACTED_PHONE]");
        sanitized = SECRET_KEY_PATTERN.matcher(sanitized).replaceAll("$1=[REDACTED_SECRET]");
        return sanitized;
    }

    /**
     * Determines whether the provided search query contains candidate or user PII
     * (email, SSN, or phone number) that should be barred from public/tenant popular query aggregations.
     */
    public static boolean containsPii(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        return EMAIL_PATTERN.matcher(text).find()
                || SSN_PATTERN.matcher(text).find()
                || PHONE_PATTERN.matcher(text).find();
    }
}

