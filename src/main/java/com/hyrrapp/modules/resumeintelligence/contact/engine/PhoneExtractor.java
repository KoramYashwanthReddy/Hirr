package com.hyrrapp.modules.resumeintelligence.contact.engine;

import com.hyrrapp.modules.resumeintelligence.contact.enums.ContactFieldStatus;
import com.hyrrapp.modules.resumeintelligence.contact.enums.ContactFieldType;
import com.hyrrapp.modules.resumeintelligence.contact.model.ExtractedContactField;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic telephone number extractor supporting international and domestic formats.
 */
@Component
public class PhoneExtractor {

    // Matches standard phone numbers with optional country code, delimiters (- . space), parentheses, and optional extension
    private static final Pattern PHONE_PATTERN = Pattern.compile(
            "(?:(?:\\+|00)(\\d{1,3})[\\s.-]*)?" + // Optional country code group 1
            "(?:\\((\\d{1,4})\\)[\\s.-]*|(\\d{1,4})[\\s.-]+)?" + // Optional area code groups 2 or 3
            "(\\d{2,5})[\\s.-]*(\\d{3,5})" + // Main digits groups 4 and 5
            "(?:[\\s.-]*(\\d{1,4}))?" + // Optional trailing digits group 6
            "(?:\\s*(?:ext|x|extension)\\.?\\s*(\\d{1,5}))?", // Optional extension group 7
            Pattern.CASE_INSENSITIVE
    );

    // Filter out common false positives: 4-digit year ranges (2018 - 2024), dates, zip codes
    private static final Pattern YEAR_RANGE_PATTERN = Pattern.compile("\\b(?:19|20)\\d{2}\\s*[-–—/]\\s*(?:(?:19|20)\\d{2}|present)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern DATE_PATTERN = Pattern.compile("\\b\\d{1,2}[/-]\\d{1,2}[/-]\\d{2,4}\\b");
    private static final Pattern IP_PATTERN = Pattern.compile("\\b\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\b");
    private static final Pattern ZIP_PLUS_4 = Pattern.compile("\\b\\d{5}-\\d{4}\\b");

    private static final Map<String, String> KNOWN_COUNTRY_CODES = Map.ofEntries(
            Map.entry("1", "US/CA"),
            Map.entry("44", "UK"),
            Map.entry("91", "IN"),
            Map.entry("61", "AU"),
            Map.entry("49", "DE"),
            Map.entry("33", "FR"),
            Map.entry("81", "JP"),
            Map.entry("86", "CN"),
            Map.entry("65", "SG"),
            Map.entry("971", "AE"),
            Map.entry("41", "CH"),
            Map.entry("31", "NL")
    );

    public static class PhoneExtractionResult {
        private final String primaryPhone;
        private final String countryCode;
        private final List<String> additionalPhones;
        private final List<ExtractedContactField> evidence;

        public PhoneExtractionResult(String primaryPhone, String countryCode, List<String> additionalPhones, List<ExtractedContactField> evidence) {
            this.primaryPhone = primaryPhone;
            this.countryCode = countryCode;
            this.additionalPhones = additionalPhones != null ? additionalPhones : new ArrayList<>();
            this.evidence = evidence != null ? evidence : new ArrayList<>();
        }

        public String getPrimaryPhone() { return primaryPhone; }
        public String getCountryCode() { return countryCode; }
        public List<String> getAdditionalPhones() { return additionalPhones; }
        public List<ExtractedContactField> getEvidence() { return evidence; }
    }

    public PhoneExtractionResult extractPhones(String text, String sourceSection, int lineOffset) {
        if (text == null || text.isBlank()) {
            return new PhoneExtractionResult(null, null, Collections.emptyList(), Collections.emptyList());
        }

        List<ExtractedContactField> evidence = new ArrayList<>();
        List<String> foundPhones = new ArrayList<>();
        String detectedCountryCode = null;
        Set<String> normalizedDigitsSet = new HashSet<>();

        String[] lines = text.split("\r?\n");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            int currentLineNumber = lineOffset + i + 1;

            Matcher matcher = PHONE_PATTERN.matcher(line);
            while (matcher.find()) {
                String candidate = matcher.group().trim();

                if (isFalsePositive(candidate, line)) {
                    continue;
                }

                String digitsOnly = candidate.replaceAll("[^0-9]", "");
                // Standard international phone numbers have between 7 and 15 digits (ITU-T E.164)
                if (digitsOnly.length() < 7 || digitsOnly.length() > 15) {
                    continue;
                }

                String cCode = matcher.group(1);
                if (cCode != null && !cCode.isBlank()) {
                    detectedCountryCode = "+" + cCode;
                }

                String ext = matcher.group(7);
                String phoneDigitsOnly = digitsOnly;
                if (ext != null && !ext.isBlank() && phoneDigitsOnly.endsWith(ext)) {
                    phoneDigitsOnly = phoneDigitsOnly.substring(0, phoneDigitsOnly.length() - ext.length());
                }

                String normalizedPhone = formatNormalizedPhone(candidate, cCode, phoneDigitsOnly, ext);

                if (normalizedDigitsSet.add(digitsOnly)) {
                    foundPhones.add(normalizedPhone);
                    evidence.add(ExtractedContactField.builder()
                            .fieldType(ContactFieldType.PHONE)
                            .rawValue(candidate)
                            .normalizedValue(normalizedPhone)
                            .status(ContactFieldStatus.EXTRACTED)
                            .sourceSection(sourceSection)
                            .startLine(currentLineNumber)
                            .endLine(currentLineNumber)
                            .ruleId("PHONE_BOUNDED_REGEX")
                            .confidenceReason("Matched deterministic phone syntax with digit bounds (7-15 digits)")
                            .isAmbiguous(false)
                            .requiresConfirmation(false)
                            .build());
                }
            }
        }

        if (foundPhones.isEmpty()) {
            return new PhoneExtractionResult(null, null, Collections.emptyList(), Collections.emptyList());
        }

        String primary = foundPhones.get(0);
        List<String> additional = foundPhones.size() > 1
                ? foundPhones.subList(1, foundPhones.size())
                : Collections.emptyList();

        return new PhoneExtractionResult(primary, detectedCountryCode, additional, evidence);
    }

    private boolean isFalsePositive(String candidate, String fullLine) {
        String lowerCandidate = candidate.toLowerCase(Locale.ROOT);
        String lowerLine = fullLine.toLowerCase(Locale.ROOT);

        // Explicit contextual rejections
        if (lowerLine.contains("zip") || lowerLine.contains("postal") ||
                lowerLine.contains("ip address") || lowerLine.contains("port") ||
                lowerLine.contains("graduated:") || lowerLine.contains("education") && lowerCandidate.matches(".*\\b(?:19|20)\\d{2}\\b.*")) {
            return true;
        }

        // Year ranges: 2018 - 2024
        if (YEAR_RANGE_PATTERN.matcher(candidate).find() || YEAR_RANGE_PATTERN.matcher(fullLine).find()) {
            String digits = candidate.replaceAll("[^0-9]", "");
            if (digits.length() == 8 && (digits.startsWith("19") || digits.startsWith("20"))) {
                return true;
            }
        }

        // Dates: 05/12/2019
        if (DATE_PATTERN.matcher(fullLine).find() || fullLine.contains("/")) {
            return true;
        }

        // IP address
        if (IP_PATTERN.matcher(candidate).find() || IP_PATTERN.matcher(fullLine).find()) {
            return true;
        }

        // Zip+4 format
        if (ZIP_PLUS_4.matcher(candidate).find() || ZIP_PLUS_4.matcher(fullLine).find()) {
            return true;
        }

        // Avoid capturing isolated 5-digit zip codes
        String digits = candidate.replaceAll("[^0-9]", "");
        if (digits.length() == 5 && !candidate.startsWith("+") && !candidate.contains("(") && !candidate.contains("-")) {
            return true;
        }

        return false;
    }

    private String formatNormalizedPhone(String raw, String countryCode, String digitsOnly, String extension) {
        String base;
        if (raw.startsWith("+")) {
            base = "+" + digitsOnly;
        } else if (countryCode != null && !countryCode.isBlank()) {
            base = "+" + countryCode.replaceAll("[^0-9]", "") + digitsOnly;
        } else if (digitsOnly.length() == 10) {
            // Standard North American number without country code
            base = "+1" + digitsOnly;
        } else if (digitsOnly.length() == 11 && digitsOnly.startsWith("1")) {
            base = "+" + digitsOnly;
        } else {
            base = raw;
        }
        if (extension != null && !extension.isBlank()) {
            return base + " x" + extension;
        }
        return base;
    }
}
