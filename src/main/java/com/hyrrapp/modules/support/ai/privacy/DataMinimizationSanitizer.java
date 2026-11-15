package com.hyrrapp.modules.support.ai.privacy;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

@Slf4j
@Component
public class DataMinimizationSanitizer {

    private static final Pattern EMAIL_PATTERN = Pattern.compile("(?i)\\b[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}\\b");
    private static final Pattern PHONE_PATTERN = Pattern.compile("\\b(\\+\\d{1,3}[- ]?)?\\(?\\d{3}\\)?[-. ]?\\d{3}[-. ]?\\d{4}\\b");
    private static final Pattern CREDIT_CARD_PATTERN = Pattern.compile("\\b(?:\\d[ -]*?){13,16}\\b");
    private static final Pattern JWT_PATTERN = Pattern.compile("ey[A-Za-z0-9_-]+\\.[A-Za-z0-9._-]+\\.[A-Za-z0-9_-]+");
    private static final Pattern API_KEY_PATTERN = Pattern.compile("(?i)(api[_-]?key|secret|token|bearer)\\s*[:=]\\s*['\"]?([a-zA-Z0-9_\\-]{16,})['\"]?");
    private static final Pattern IPV4_PATTERN = Pattern.compile("\\b(?:\\d{1,3}\\.){3}\\d{1,3}\\b");

    public String sanitize(String input, boolean redactEmails, boolean redactPhones, boolean redactIdentifiers) {
        if (input == null || input.isEmpty()) {
            return input;
        }

        String result = input;

        // High-security always-redacted targets
        result = JWT_PATTERN.matcher(result).replaceAll("[REDACTED_JWT_TOKEN]");
        result = CREDIT_CARD_PATTERN.matcher(result).replaceAll("[REDACTED_CREDIT_CARD]");
        result = API_KEY_PATTERN.matcher(result).replaceAll("$1: [REDACTED_SECRET]");

        if (redactEmails) {
            result = EMAIL_PATTERN.matcher(result).replaceAll("[REDACTED_EMAIL]");
        }

        if (redactPhones) {
            result = PHONE_PATTERN.matcher(result).replaceAll("[REDACTED_PHONE]");
        }

        if (redactIdentifiers) {
            result = IPV4_PATTERN.matcher(result).replaceAll("[REDACTED_IP]");
        }

        return result;
    }
}

