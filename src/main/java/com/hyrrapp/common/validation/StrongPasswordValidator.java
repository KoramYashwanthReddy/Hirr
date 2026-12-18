package com.hyrrapp.common.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.Locale;
import java.util.Set;

public final class StrongPasswordValidator implements ConstraintValidator<StrongPassword, String> {
    private static final Set<String> COMMON_PASSWORDS = Set.of(
            "password", "password1", "password123", "123456", "12345678", "123456789",
            "1234567890", "qwerty", "qwerty123", "1q2w3e4r", "admin", "admin123",
            "letmein", "welcome", "welcome1", "iloveyou", "monkey", "dragon", "football",
            "changeme", "abc123", "linkedin", "hyrrapp", "hirrapp"
    );

    private boolean optional;

    @Override
    public void initialize(StrongPassword constraint) {
        optional = constraint.optional();
    }

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null || value.isBlank()) return optional;
        return isAcceptable(value);
    }

    public static boolean isAcceptable(String value) {
        if (value == null) return false;
        int length = value.codePointCount(0, value.length());
        return length >= 15 && length <= 256
                && !COMMON_PASSWORDS.contains(value.toLowerCase(Locale.ROOT));
    }
}
