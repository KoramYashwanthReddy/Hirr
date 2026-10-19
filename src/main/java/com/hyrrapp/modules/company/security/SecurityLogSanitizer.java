package com.hyrrapp.modules.company.security;

/**
 * Enterprise Log Sanitizer to prevent Log Forging / Log Injection (CWE-117) and credential leakage.
 */
public final class SecurityLogSanitizer {

    private SecurityLogSanitizer() {}

    /**
     * Sanitizes untrusted user or network input before logging.
     * Replaces CR and LF with underscores and truncates to max 200 characters.
     */
    public static String sanitize(String input) {
        if (input == null) return "null";
        String cleaned = input.replace('\r', '_').replace('\n', '_');
        if (cleaned.length() > 200) {
            return cleaned.substring(0, 197) + "...";
        }
        return cleaned;
    }

    /**
     * Masks sensitive tokens or credentials (showing only last 4 characters).
     */
    public static String maskSensitive(String secret) {
        if (secret == null || secret.isBlank()) return "[EMPTY]";
        if (secret.length() <= 4) return "****";
        return "****" + secret.substring(secret.length() - 4);
    }
}
