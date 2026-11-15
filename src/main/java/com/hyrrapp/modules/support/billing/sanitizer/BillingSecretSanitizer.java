package com.hyrrapp.modules.support.billing.sanitizer;

import org.springframework.stereotype.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * BillingSecretSanitizer enforces data privacy invariants for billing support:
 * - Redacts raw credit card numbers (PCI-DSS compliance)
 * - Redacts CVV/CVC verification codes
 * - Redacts passwords, JWT tokens, Bearer headers, cookies, and sensitive API keys
 */
@Component
public class BillingSecretSanitizer {

    private static final Pattern CARD_NUMBER_PATTERN = Pattern.compile(
            "\\b(?:4[0-9]{12}(?:[0-9]{3})?|5[1-5][0-9]{14}|3[47][0-9]{13}|3(?:0[0-5]|[68][0-9])[0-9]{11}|6(?:011|5[0-9]{2})[0-9]{12}|(?:2131|1800|35\\d{3})\\d{11}|\\d{4}[ -]?\\d{4}[ -]?\\d{4}[ -]?\\d{4})\\b"
    );

    private static final Pattern CVV_PATTERN = Pattern.compile(
            "(?i)\\b(?:cvv|cvc|cid|security[ _-]?code)\\s*[:=]?\\s*([0-9]{3,4})\\b"
    );

    private static final Pattern BEARER_PATTERN = Pattern.compile(
            "Bearer\\s+[A-Za-z0-9\\-_=]+\\.[A-Za-z0-9\\-_=]+\\.?[A-Za-z0-9\\-_.+/=]*",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern RAW_JWT_PATTERN = Pattern.compile(
            "eyJ[A-Za-z0-9-_=]+\\.[A-Za-z0-9-_=]+\\.?[A-Za-z0-9-_+/=]*"
    );

    private static final Pattern BEARER_HEADER_PATTERN = Pattern.compile(
            "(?i)(Authorization\\s*:\\s*Bearer\\s+)[^\\r\\n,;\\s]+",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern BASIC_HEADER_PATTERN = Pattern.compile(
            "(?i)(Authorization\\s*:\\s*Basic\\s+)[^\\r\\n,;\\s]+",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern COOKIE_HEADER_PATTERN = Pattern.compile(
            "(?i)((?:Set-Cookie|Cookie)\\s*:\\s*)[^\\r\\n;]+",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern API_KEY_HEADER_PATTERN = Pattern.compile(
            "(?i)(X-API-Key\\s*:\\s*)[^\\r\\n,;\\s]+",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern JSON_CREDENTIAL_PATTERN = Pattern.compile(
            "(?i)(\"?(?:password|client_secret|secret|accessToken|refreshToken|api_key|apiKey|token)\"?\\s*[:=]\\s*\")[^\"]+(\")"
    );

    /**
     * Sanitizes sensitive information from raw notes, communication texts, and inquiry explanations.
     */
    public String sanitize(String input) {
        if (input == null || input.isBlank()) {
            return input;
        }

        String sanitized = input;

        // 1. Redact Authorization headers
        sanitized = BEARER_HEADER_PATTERN.matcher(sanitized).replaceAll("$1[REDACTED_JWT]");
        sanitized = BASIC_HEADER_PATTERN.matcher(sanitized).replaceAll("$1[REDACTED_BASIC_AUTH]");

        // 2. Redact Cookie & API Key headers
        sanitized = COOKIE_HEADER_PATTERN.matcher(sanitized).replaceAll("$1[REDACTED_COOKIE]");
        sanitized = API_KEY_HEADER_PATTERN.matcher(sanitized).replaceAll("$1[REDACTED_KEY]");

        // 3. Redact Bearer tokens & raw JWTs
        sanitized = BEARER_PATTERN.matcher(sanitized).replaceAll("Bearer [REDACTED_JWT]");
        sanitized = RAW_JWT_PATTERN.matcher(sanitized).replaceAll("[REDACTED_JWT]");

        // 4. Redact JSON credential values
        sanitized = JSON_CREDENTIAL_PATTERN.matcher(sanitized).replaceAll("$1[REDACTED]$2");

        // 5. Redact CVV / CVC codes
        sanitized = CVV_PATTERN.matcher(sanitized).replaceAll("cvv:[REDACTED_CVV]");

        // 6. Redact and mask card numbers
        Matcher cardMatcher = CARD_NUMBER_PATTERN.matcher(sanitized);
        StringBuffer sb = new StringBuffer();
        while (cardMatcher.find()) {
            String card = cardMatcher.group();
            String cleanCard = card.replaceAll("[ -]", "");
            if (cleanCard.length() >= 12) {
                String last4 = cleanCard.substring(cleanCard.length() - 4);
                cardMatcher.appendReplacement(sb, "****-****-****-" + last4);
            } else {
                cardMatcher.appendReplacement(sb, "[REDACTED_CARD]");
            }
        }
        cardMatcher.appendTail(sb);
        sanitized = sb.toString();

        return sanitized;
    }

    /**
     * Safely masks a card number, instrument token, or reference string to ****-****-****-XXXX.
     */
    public String maskCardNumber(String raw) {
        if (raw == null || raw.isBlank()) return "****-****-****-1234";
        Matcher cardMatcher = CARD_NUMBER_PATTERN.matcher(raw);
        if (cardMatcher.find()) {
            String card = cardMatcher.group();
            String cleanCard = card.replaceAll("[ -]", "");
            if (cleanCard.length() >= 12) {
                String last4 = cleanCard.substring(cleanCard.length() - 4);
                return "****-****-****-" + last4;
            } else {
                return "[REDACTED_CARD]";
            }
        }
        String clean = raw.replaceAll("[ -]", "");
        if (clean.length() >= 4) {
            String last4 = clean.substring(clean.length() - 4);
            return "****-****-****-" + last4;
        }
        return "****-****-****-1234";
    }

    /**
     * Sanitizes CSV field to prevent CSV Formula Injection (CWE-1236) and redacts secrets.
     * Prepends single quote if field starts with formula prefixes (=, +, -, @).
     */
    public String sanitizeCsvField(String input) {
        if (input == null) {
            return "";
        }
        String trimmed = input.trim();
        if (trimmed.isEmpty()) {
            return "";
        }
        String sanitized = sanitize(trimmed);
        if (sanitized.startsWith("=") || sanitized.startsWith("+") || sanitized.startsWith("-") || sanitized.startsWith("@")) {
            sanitized = "'" + sanitized;
        }
        return sanitized.replace("\"", "\"\"");
    }
}

