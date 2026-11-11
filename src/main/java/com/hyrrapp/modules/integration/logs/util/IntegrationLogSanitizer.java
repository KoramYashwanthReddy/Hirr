package com.hyrrapp.modules.integration.logs.util;

import com.hyrrapp.common.observability.logging.SensitiveDataRedactor;

import java.util.regex.Pattern;

/**
 * Sanitizes integration audit and diagnostic text before it is stored or logged.
 */
public final class IntegrationLogSanitizer {

    private static final int MAX_DIAGNOSTIC_LENGTH = 500;
    private static final Pattern KEY_VALUE_SECRET = Pattern.compile(
            "(?i)\\b(password|client[_-]?secret|token|api[_-]?key|secret|webhook[_-]?secret)\\s*[:=]\\s*([^\\s,;&]+)");
    private static final Pattern OPENAI_KEY = Pattern.compile("\\bsk-[A-Za-z0-9_-]{12,}\\b");
    private static final Pattern WEBHOOK_SECRET = Pattern.compile("\\bwhsec_[A-Za-z0-9_-]+\\b");
    private static final Pattern BEARER_TOKEN = Pattern.compile("(?i)Bearer\\s+[^\\s,;]+(?:\\.[^\\s,;]+){0,2}");

    private IntegrationLogSanitizer() {
    }

    /**
     * Redacts credentials using the shared application policy and neutralizes line breaks
     * so untrusted input cannot forge additional log records.
     */
    public static String sanitize(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }

        String sanitized = SensitiveDataRedactor.redact(value);
        sanitized = BEARER_TOKEN.matcher(sanitized).replaceAll("Bearer ***");
        sanitized = KEY_VALUE_SECRET.matcher(sanitized).replaceAll("$1: ***");
        sanitized = OPENAI_KEY.matcher(sanitized).replaceAll("sk-***");
        sanitized = WEBHOOK_SECRET.matcher(sanitized).replaceAll("whsec_***");
        sanitized = sanitized.replaceAll("[\\r\\n]+", " ")
                .replaceAll(" {2,}", " ")
                .trim();

        if (sanitized.length() > MAX_DIAGNOSTIC_LENGTH) {
            sanitized = sanitized.substring(0, MAX_DIAGNOSTIC_LENGTH) + "... [truncated]";
        }
        return sanitized;
    }
}
