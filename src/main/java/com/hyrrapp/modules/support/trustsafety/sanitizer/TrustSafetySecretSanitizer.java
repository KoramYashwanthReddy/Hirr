package com.hyrrapp.modules.support.trustsafety.sanitizer;

import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

@Component
public class TrustSafetySecretSanitizer {

    private static final Pattern BEARER_PATTERN = Pattern.compile("Bearer\\s+[A-Za-z0-9\\-._~+/]+=*", Pattern.CASE_INSENSITIVE);
    private static final Pattern BASIC_AUTH_PATTERN = Pattern.compile("Basic\\s+[A-Za-z0-9+/=]+", Pattern.CASE_INSENSITIVE);
    private static final Pattern KEY_VALUE_SECRET_PATTERN = Pattern.compile("(?i)(api[_-]?key|secret|password|passwd|access[_-]?token|auth[_-]?token)\\s*[:=]\\s*['\"]?([^\\s,'\"]+)['\"]?");
    private static final Pattern JSON_SECRET_PATTERN = Pattern.compile("(?i)\"(authorization|token|password|apiKey|apiSecret)\"\\s*:\\s*\"[^\"]+\"");

    public String sanitize(String input) {
        if (input == null || input.isBlank()) {
            return input;
        }

        String result = input;
        result = BEARER_PATTERN.matcher(result).replaceAll("Bearer [REDACTED_CREDENTIAL]");
        result = BASIC_AUTH_PATTERN.matcher(result).replaceAll("Basic [REDACTED_CREDENTIAL]");
        result = KEY_VALUE_SECRET_PATTERN.matcher(result).replaceAll("$1=[REDACTED_SECRET]");
        result = JSON_SECRET_PATTERN.matcher(result).replaceAll("\"$1\":\"[REDACTED_SECRET]\"");

        return result;
    }

    /**
     * Sanitizes CSV cell values to prevent spreadsheet formula injection (CSV Injection).
     * Any cell starting with '=', '+', '-', or '@' is prefixed with a single quote (').
     */
    public String sanitizeCsvField(String field) {
        if (field == null) {
            return "";
        }
        String trimmed = field.trim();
        if (trimmed.startsWith("=") || trimmed.startsWith("+") || trimmed.startsWith("-") || trimmed.startsWith("@")) {
            return "'" + trimmed;
        }
        return trimmed;
    }
}

