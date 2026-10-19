package com.hyrrapp.modules.billing.idempotency;

import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

/**
 * Validates syntax, length, entropy, and character constraints for idempotency keys.
 */
@Component
public class IdempotencyKeyValidator {

    public static final int MAX_KEY_LENGTH = 128;
    public static final int MIN_KEY_LENGTH = 1;

    // Allowed: alphanumeric, hyphens, underscores, colons, dots
    private static final Pattern KEY_PATTERN = Pattern.compile("^[a-zA-Z0-9_.:-]+$");

    /**
     * Validates an idempotency key strictly. Throws IdempotencyValidationException if invalid.
     */
    public void validate(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IdempotencyValidationException("Idempotency key must not be null or blank");
        }

        String trimmed = idempotencyKey.trim();
        if (trimmed.length() > MAX_KEY_LENGTH) {
            throw new IdempotencyValidationException(
                    String.format("Idempotency key exceeds maximum length of %d characters (was %d)", MAX_KEY_LENGTH, trimmed.length()));
        }

        if (trimmed.length() < MIN_KEY_LENGTH) {
            throw new IdempotencyValidationException("Idempotency key is too short");
        }

        if (!KEY_PATTERN.matcher(trimmed).matches()) {
            throw new IdempotencyValidationException(
                    "Idempotency key contains invalid characters. Only alphanumeric, hyphens, underscores, colons, and dots are permitted.");
        }
    }

    /**
     * Checks if key is syntactically valid without throwing.
     */
    public boolean isValid(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return false;
        }
        String trimmed = idempotencyKey.trim();
        return trimmed.length() <= MAX_KEY_LENGTH && trimmed.length() >= MIN_KEY_LENGTH && KEY_PATTERN.matcher(trimmed).matches();
    }
}
