package com.hyrrapp.common.fieldauth;

import java.math.BigDecimal;
import java.util.Locale;

import static com.hyrrapp.common.fieldauth.FieldAuthorizationModels.MaskingProfile;

/** Safe display transformation. Any unsupported value is redacted, never returned raw. */
public final class SensitiveDataMasker {
    private static final String REDACTED = "[REDACTED]";

    private SensitiveDataMasker() { }

    public static Object mask(Object value, MaskingProfile profile) {
        if (value == null) return null;
        if (profile == null || profile == MaskingProfile.NONE) return REDACTED;
        return switch (profile) {
            case REDACT -> REDACTED;
            case EMAIL -> email(value);
            case PHONE, IDENTIFIER -> suffix(value, 4);
            case FINANCIAL -> financial(value);
            case NONE -> REDACTED;
        };
    }

    private static String email(Object value) {
        String text = String.valueOf(value).trim();
        int at = text.indexOf('@');
        if (at <= 0 || at == text.length() - 1) return REDACTED;
        return visible(text.substring(0, at), 1) + "@" + text.substring(at + 1).toLowerCase(Locale.ROOT);
    }

    private static String suffix(Object value, int exposed) {
        String text = String.valueOf(value);
        if (text.isBlank()) return REDACTED;
        return visible(text, exposed);
    }

    private static String visible(String text, int exposed) {
        int count = text.codePointCount(0, text.length());
        if (count <= exposed) return REDACTED;
        int boundary = text.offsetByCodePoints(0, count - exposed);
        return "*".repeat(Math.max(3, count - exposed)) + text.substring(boundary);
    }

    private static String financial(Object value) {
        if (value instanceof BigDecimal || value instanceof Number) return "[AMOUNT REDACTED]";
        return REDACTED;
    }
}
