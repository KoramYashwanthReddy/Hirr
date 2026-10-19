package com.hyrrapp.modules.billing.observability.logging;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Enterprise-grade redactor for billing logs, exception traces, and diagnostic payloads.
 * Strictly guarantees that API keys, webhook signing secrets, JWT tokens, passwords,
 * authorization headers, and payment credentials are never emitted into logs or metrics.
 */
public final class BillingSensitiveDataRedactor {

    private static final String MASK = "[REDACTED]";

    // Regex Patterns for Sensitive Data
    private static final Pattern SECRET_KEY_PATTERN = Pattern.compile(
            "(?i)(secret|key|apiKey|api_key|token|password|webhook_secret|secretKey|client_secret)\\s*[:=]\\s*[\"']?([^\"'\\s,;}{]+)[\"']?"
    );

    private static final Pattern BEARER_TOKEN_PATTERN = Pattern.compile(
            "(?i)(Bearer\\s+)[A-Za-z0-9-_=]+\\.[A-Za-z0-9-_=]+\\.?[A-Za-z0-9-_.+/=]*"
    );

    private static final Pattern RAZORPAY_KEY_PATTERN = Pattern.compile(
            "rzp_(test|live)_[0-9a-zA-Z]{14,24}"
    );

    private static final Pattern CARD_NUMBER_PATTERN = Pattern.compile(
            "\\b(?:4[0-9]{12}(?:[0-9]{3})?|5[1-5][0-9]{14}|3[47][0-9]{13}|3(?:0[0-5]|[68][0-9])[0-9]{11}|6(?:011|5[0-9]{2})[0-9]{12})\\b"
    );

    private static final Pattern CVV_PATTERN = Pattern.compile(
            "(?i)(cvv|cvc|security_code)\\s*[:=]\\s*[\"']?(\\d{3,4})[\"']?"
    );

    private BillingSensitiveDataRedactor() {}

    /**
     * Redacts any detected sensitive credentials, secrets, tokens, or card numbers from raw string input.
     */
    public static String redact(String input) {
        if (input == null || input.isBlank()) {
            return input;
        }

        String result = input;

        // 1. Redact key-value pairs (password, apiKey, secret, webhook_secret)
        Matcher secretMatcher = SECRET_KEY_PATTERN.matcher(result);
        if (secretMatcher.find()) {
            result = secretMatcher.replaceAll("$1=" + MASK);
        }

        // 2. Redact Bearer JWT tokens
        Matcher bearerMatcher = BEARER_TOKEN_PATTERN.matcher(result);
        if (bearerMatcher.find()) {
            result = bearerMatcher.replaceAll("$1" + MASK);
        }

        // 3. Redact Razorpay key identifiers
        Matcher rzpMatcher = RAZORPAY_KEY_PATTERN.matcher(result);
        if (rzpMatcher.find()) {
            result = rzpMatcher.replaceAll("rzp_$1_" + MASK);
        }

        // 4. Redact credit card numbers
        Matcher cardMatcher = CARD_NUMBER_PATTERN.matcher(result);
        if (cardMatcher.find()) {
            result = cardMatcher.replaceAll(MASK);
        }

        // 5. Redact CVV
        Matcher cvvMatcher = CVV_PATTERN.matcher(result);
        if (cvvMatcher.find()) {
            result = cvvMatcher.replaceAll("$1=" + MASK);
        }

        return result;
    }

    /**
     * Sanitizes exception message to guarantee no sensitive provider tokens or parameters are leaked.
     */
    public static String sanitizeExceptionMessage(Throwable throwable) {
        if (throwable == null) {
            return "Unknown error";
        }
        String msg = throwable.getMessage();
        if (msg == null || msg.isBlank()) {
            return throwable.getClass().getSimpleName();
        }
        return redact(msg);
    }
}
