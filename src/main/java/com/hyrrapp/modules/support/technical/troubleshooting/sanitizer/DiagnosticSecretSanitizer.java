package com.hyrrapp.modules.support.technical.troubleshooting.sanitizer;

import org.springframework.stereotype.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * DiagnosticSecretSanitizer enforces the strict secret redaction invariant:
 * Passwords, raw JWT tokens, refresh tokens, auth headers, cookies, and sensitive API keys
 * must never be persisted or displayed in diagnostic error observations or troubleshooting notes.
 */
@Component
public class DiagnosticSecretSanitizer {

    private static final Pattern BEARER_PATTERN = Pattern.compile(
            "Bearer\\s+[A-Za-z0-9\\-_=]+\\.[A-Za-z0-9\\-_=]+\\.?[A-Za-z0-9\\-_.+/=]*",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern RAW_JWT_PATTERN = Pattern.compile(
            "eyJ[A-Za-z0-9-_=]+\\.[A-Za-z0-9-_=]+\\.?[A-Za-z0-9-_+/=]*"
    );

    private static final Pattern BEARER_HEADER_PATTERN = Pattern.compile(
            "(?i)(Authorization\\s*:\\s*Bearer\\s+)[^\\r\\n,;]+",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern BASIC_HEADER_PATTERN = Pattern.compile(
            "(?i)(Authorization\\s*:\\s*Basic\\s+)[^\\r\\n,;]+",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern COOKIE_HEADER_PATTERN = Pattern.compile(
            "(?i)((?:Set-Cookie|Cookie)\\s*:\\s*)[^\\r\\n;]+",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern API_KEY_HEADER_PATTERN = Pattern.compile(
            "(?i)(X-API-Key\\s*:\\s*)[^\\r\\n,;]+",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern JSON_CREDENTIAL_PATTERN = Pattern.compile(
            "(?i)(\"?(?:password|client_secret|secret|accessToken|refreshToken|api_key|apiKey|token)\"?\\s*[:=]\\s*\")[^\"]+(\")"
    );

    private static final Pattern QUERY_PARAM_CREDENTIAL_PATTERN = Pattern.compile(
            "(?i)((?:password|client_secret|secret|access_token|refresh_token|apiKey|api_key)=)[^&\\s,]+"
    );

    /**
     * Sanitizes sensitive information from raw log excerpts, error summaries, and details.
     */
    public String sanitize(String input) {
        if (input == null || input.isBlank()) {
            return input;
        }

        String sanitized = input;

        // 1. Redact Authorization headers
        sanitized = BEARER_HEADER_PATTERN.matcher(sanitized).replaceAll("$1[REDACTED_JWT]");
        sanitized = BASIC_HEADER_PATTERN.matcher(sanitized).replaceAll("$1[REDACTED_BASIC_AUTH]");

        // 2. Redact Cookie headers
        sanitized = COOKIE_HEADER_PATTERN.matcher(sanitized).replaceAll("$1[REDACTED_COOKIE]");

        // 3. Redact API Key headers
        sanitized = API_KEY_HEADER_PATTERN.matcher(sanitized).replaceAll("$1[REDACTED_KEY]");

        // 4. Redact Bearer tokens
        sanitized = BEARER_PATTERN.matcher(sanitized).replaceAll("Bearer [REDACTED_JWT]");

        // 5. Redact raw JWTs
        sanitized = RAW_JWT_PATTERN.matcher(sanitized).replaceAll("[REDACTED_JWT]");

        // 6. Redact JSON credential values
        sanitized = JSON_CREDENTIAL_PATTERN.matcher(sanitized).replaceAll("$1[REDACTED]$2");

        // 7. Redact Query param credentials
        sanitized = QUERY_PARAM_CREDENTIAL_PATTERN.matcher(sanitized).replaceAll("$1[REDACTED]");

        return sanitized;
    }
}
