package com.hyrrapp.modules.support.attachment.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@Slf4j
public class SensitiveDataDetector {

    // Regex Patterns
    private static final Pattern CARD_PATTERN = Pattern.compile("\\b(?:4[0-9]{3}[ -]?[0-9]{4}[ -]?[0-9]{4}[ -]?[0-9]{4}|5[1-5][0-9]{2}[ -]?[0-9]{4}[ -]?[0-9]{4}[ -]?[0-9]{4}|3[47][0-9]{2}[ -]?[0-9]{6}[ -]?[0-9]{5}|6(?:011|5[0-9]{2})[ -]?[0-9]{4}[ -]?[0-9]{4}[ -]?[0-9]{4}|[0-9]{13,19})\\b");
    private static final Pattern SSN_PATTERN = Pattern.compile("\\b(?!000|666|9\\d{2})\\d{3}-(?!00)\\d{2}-(?!0000)\\d{4}\\b");
    private static final Pattern PRIVATE_KEY_PATTERN = Pattern.compile("-----BEGIN [A-Z ]*PRIVATE KEY-----");
    private static final Pattern API_KEY_PATTERN = Pattern.compile("\\b(?:AIzaSy[0-9A-Za-z_-]{33}|ghp_[0-9A-Za-z]{36})\\b");

    public record DetectionResult(boolean detected, String category, String confidence) {
        public static final DetectionResult NONE = new DetectionResult(false, null, "NONE");
    }

    public DetectionResult inspect(byte[] content, String mediaType) {
        if (content == null || content.length == 0) {
            return DetectionResult.NONE;
        }

        // Bounded text conversion for inspection (up to 1MB)
        int inspectLen = Math.min(content.length, 1024 * 1024);
        String text = new String(content, 0, inspectLen, StandardCharsets.UTF_8);

        // 1. Private Keys
        if (PRIVATE_KEY_PATTERN.matcher(text).find()) {
            log.info("Sensitive data detected: PRIVATE_KEY");
            return new DetectionResult(true, "PRIVATE_KEY", "HIGH");
        }

        // 2. High-entropy API Keys / Tokens
        if (API_KEY_PATTERN.matcher(text).find()) {
            log.info("Sensitive data detected: API_CREDENTIAL");
            return new DetectionResult(true, "API_CREDENTIAL", "HIGH");
        }

        // 3. Social Security Numbers
        if (SSN_PATTERN.matcher(text).find()) {
            log.info("Sensitive data detected: PERSONAL_IDENTIFIER");
            return new DetectionResult(true, "PERSONAL_IDENTIFIER", "MEDIUM");
        }

        // 4. Payment Cards with Luhn check
        Matcher cardMatcher = CARD_PATTERN.matcher(text);
        while (cardMatcher.find()) {
            String candidate = cardMatcher.group().replaceAll("[ -]", "");
            if (candidate.length() >= 13 && candidate.length() <= 19 && isValidLuhn(candidate)) {
                log.info("Sensitive data detected: PAYMENT_CARD");
                return new DetectionResult(true, "PAYMENT_CARD", "HIGH");
            }
        }

        return DetectionResult.NONE;
    }

    private boolean isValidLuhn(String number) {
        int sum = 0;
        boolean alternate = false;
        for (int i = number.length() - 1; i >= 0; i--) {
            int n = Integer.parseInt(number.substring(i, i + 1));
            if (alternate) {
                n *= 2;
                if (n > 9) {
                    n = (n % 10) + 1;
                }
            }
            sum += n;
            alternate = !alternate;
        }
        return (sum % 10 == 0);
    }
}
