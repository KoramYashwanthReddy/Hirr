package com.hyrrapp.modules.support.incident.sanitizer;

import org.springframework.stereotype.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Sanitizes incident descriptions, operational notes, and timeline details
 * to prevent accidental exposure of raw credentials, bearer tokens, or injection payloads.
 */
@Component
public class MajorIncidentSecretSanitizer {

    private static final Pattern BEARER_PATTERN = Pattern.compile(
            "Bearer\\s+[A-Za-z0-9\\-_=]+\\.[A-Za-z0-9\\-_=]+\\.?[A-Za-z0-9\\-_.+/=]*",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern RAW_JWT_PATTERN = Pattern.compile(
            "eyJ[A-Za-z0-9-_=]+\\.[A-Za-z0-9-_=]+\\.?[A-Za-z0-9-_+/=]*"
    );

    private static final Pattern JSON_CREDENTIAL_PATTERN = Pattern.compile(
            "(?i)(\"?(?:password|client_secret|secret|accessToken|refreshToken|api_key|apiKey|token)\"?\\s*[:=]\\s*\")[^\"]+(\")"
    );

    public String sanitize(String input) {
        if (input == null || input.isBlank()) {
            return input;
        }

        String sanitized = BEARER_PATTERN.matcher(input).replaceAll("Bearer [REDACTED_TOKEN]");
        sanitized = RAW_JWT_PATTERN.matcher(sanitized).replaceAll("[REDACTED_JWT]");

        Matcher jsonMatcher = JSON_CREDENTIAL_PATTERN.matcher(sanitized);
        if (jsonMatcher.find()) {
            sanitized = jsonMatcher.replaceAll("$1[REDACTED_CREDENTIAL]$2");
        }

        return sanitized;
    }
}

