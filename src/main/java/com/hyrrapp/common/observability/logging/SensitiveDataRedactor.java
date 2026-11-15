package com.hyrrapp.common.observability.logging;

import java.util.regex.Pattern;

/**
 * Enterprise sensitive data redaction utility (Module 05).
 * Prevents credentials, JWTs, refresh tokens, OTPs, API keys, HMAC secrets,
 * credit cards, and sensitive personal information from leaking into structured logs and traces.
 */
public final class SensitiveDataRedactor {

    private static final String REDACTED_MARKER = "[REDACTED]";

    // Pattern matching passwords in JSON or query params: "password": "...", password=...
    private static final Pattern PASSWORD_PATTERN = Pattern.compile(
            "(?i)(\"?(?:password|pass|newPassword|confirmPassword|currentPassword|clientSecret)\"?\\s*[:=]\\s*\")([^\"]+)(\")",
            Pattern.CASE_INSENSITIVE
    );

    // Pattern matching JWT or Bearer authorization headers: Bearer eyJ...
    private static final Pattern JWT_BEARER_PATTERN = Pattern.compile(
            "Bearer\\s+[A-Za-z0-9-_=]+\\.[A-Za-z0-9-_=]+\\.?[A-Za-z0-9-_.+/=]*",
            Pattern.CASE_INSENSITIVE
    );

    // Pattern matching refresh tokens / raw API tokens / secret keys
    private static final Pattern TOKEN_PATTERN = Pattern.compile(
            "(?i)(\"?(?:refreshToken|token|apiKey|secret|privateKey|internalServiceKey|keySecret|webhookSecret|razorpayKeySecret|razorpayWebhookSecret)\"?\\s*[:=]\\s*\")([^\"]+)(\")",
            Pattern.CASE_INSENSITIVE
    );

    // Pattern matching Razorpay Key IDs (rzp_live_... / rzp_test_...)
    private static final Pattern RAZORPAY_KEY_PATTERN = Pattern.compile(
            "\\b(rzp_(?:live|test)_[A-Za-z0-9]{10,24})\\b"
    );

    // Pattern matching OTP codes: "otp": "123456"
    private static final Pattern OTP_PATTERN = Pattern.compile(
            "(?i)(\"?(?:otp|verificationCode|securityCode)\"?\\s*[:=]\\s*\")([^\"]+)(\")",
            Pattern.CASE_INSENSITIVE
    );

    // Pattern matching credit card numbers (Visa, Mastercard, Amex, Discover 13-19 digits)
    private static final Pattern CREDIT_CARD_PATTERN = Pattern.compile(
            "\\b(?:4[0-9]{12}(?:[0-9]{3})?|5[1-5][0-9]{14}|3[47][0-9]{13}|6(?:011|5[0-9]{2})[0-9]{12})\\b"
    );

    // Pattern matching CVV / CVC
    private static final Pattern CVV_PATTERN = Pattern.compile(
            "(?i)(\"?(?:cvv|cvc|cardVerificationValue)\"?\\s*[:=]\\s*\"?)([0-9]{3,4})(\"?)",
            Pattern.CASE_INSENSITIVE
    );

    // Pattern matching unquoted key=value or key: value pairs (e.g. query strings or logs)
    private static final Pattern UNQUOTED_PARAM_PATTERN = Pattern.compile(
            "(?i)(\\b(?:password|pass|newPassword|confirmPassword|currentPassword|clientSecret|refreshToken|token|apiKey|secret|privateKey|internalServiceKey|keySecret|webhookSecret|razorpayKeySecret|razorpayWebhookSecret|otp)\\s*[:=]\\s*)([^\"'\\s,;&]+)",
            Pattern.CASE_INSENSITIVE
    );

    // Pattern matching standard email addresses
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "([a-zA-Z0-9_.+-])[a-zA-Z0-9_.+-]*@([a-zA-Z0-9-]+\\.[a-zA-Z0-9-.]+)"
    );

    private SensitiveDataRedactor() {
        // utility class
    }

    /**
     * Redacts all sensitive fields, credentials, tokens, secrets, and payment data from text.
     */
    public static String redact(String input) {
        if (input == null || input.isBlank()) {
            return input;
        }

        String result = input;
        result = JWT_BEARER_PATTERN.matcher(result).replaceAll("Bearer " + REDACTED_MARKER);
        result = PASSWORD_PATTERN.matcher(result).replaceAll("$1" + REDACTED_MARKER + "$3");
        result = TOKEN_PATTERN.matcher(result).replaceAll("$1" + REDACTED_MARKER + "$3");
        result = OTP_PATTERN.matcher(result).replaceAll("$1" + REDACTED_MARKER + "$3");
        result = UNQUOTED_PARAM_PATTERN.matcher(result).replaceAll("$1" + REDACTED_MARKER);
        result = CVV_PATTERN.matcher(result).replaceAll("$1" + REDACTED_MARKER + "$3");
        result = RAZORPAY_KEY_PATTERN.matcher(result).replaceAll("rzp_****[REDACTED]");
        result = CREDIT_CARD_PATTERN.matcher(result).replaceAll(REDACTED_MARKER);

        return result;
    }

    /**
     * Masks an email address for safe audit logging (e.g. alice.smith@corp.com -> a***@corp.com).
     */
    public static String maskEmail(String email) {
        if (email == null || email.isBlank()) {
            return "unknown";
        }
        var matcher = EMAIL_PATTERN.matcher(email.trim());
        if (matcher.matches()) {
            return matcher.group(1) + "***@" + matcher.group(2);
        }
        return email.length() > 2 ? email.charAt(0) + "***" : "***";
    }

    /**
     * Sanitizes exception messages to prevent stack traces, SQL internals, and secrets from leaking.
     */
    public static String sanitizeExceptionMessage(Throwable throwable) {
        if (throwable == null || throwable.getMessage() == null) {
            return "Internal operation failure";
        }
        return sanitizeExceptionMessage(throwable.getMessage());
    }

    /**
     * Sanitizes raw exception message string.
     */
    public static String sanitizeExceptionMessage(String msg) {
        if (msg == null) return "Unknown Error";
        if (msg.contains("org.postgresql") || msg.contains("postgresql") || msg.contains("jdbc:")
                || msg.contains("org.hibernate") || msg.contains("syntax error at or near")
                || msg.contains("HikariPool") || msg.contains("Connection refused")) {
            return "A database operation failed while processing the request";
        }
        return redact(msg);
    }

    /**
     * Sanitizes a log message by redacting sensitive data and neutralizing carriage returns
     * and newlines to prevent CWE-117 log injection / log forging.
     */
    public static String sanitizeLogMessage(String msg) {
        if (msg == null) return "";
        String redacted = redact(msg);
        return redacted.replace('\r', ' ').replace('\n', ' ');
    }
}
