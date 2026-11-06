package com.hyrrapp.modules.resumeintelligence.experience.engine;

import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic date parser for candidate employment records.
 * Supports month-year, year-only, numeric dates, and ongoing employment indicators.
 */
@Component
public class EmploymentDateExtractor {

    private static final Map<String, String> MONTH_MAP = Map.ofEntries(
            Map.entry("jan", "01"), Map.entry("january", "01"),
            Map.entry("feb", "02"), Map.entry("february", "02"),
            Map.entry("mar", "03"), Map.entry("march", "03"),
            Map.entry("apr", "04"), Map.entry("april", "04"),
            Map.entry("may", "05"),
            Map.entry("jun", "06"), Map.entry("june", "06"),
            Map.entry("jul", "07"), Map.entry("july", "07"),
            Map.entry("aug", "08"), Map.entry("august", "08"),
            Map.entry("sep", "09"), Map.entry("sept", "09"), Map.entry("september", "09"),
            Map.entry("oct", "10"), Map.entry("october", "10"),
            Map.entry("nov", "11"), Map.entry("november", "11"),
            Map.entry("dec", "12"), Map.entry("december", "12")
    );

    private static final String MONTH_REGEX = "(?:Jan(?:uary)?|Feb(?:ruary)?|Mar(?:ch)?|Apr(?:il)?|May|Jun(?:e)?|Jul(?:y)?|Aug(?:ust)?|Sep(?:tember|t)?|Oct(?:ober)?|Nov(?:ember)?|Dec(?:ember)?)";
    private static final String YEAR_REGEX = "(?:19|20)\\d{2}";
    private static final String CURRENT_REGEX = "(?:Present|Current|Till date|To date|Ongoing|Now|Active)";
    private static final String SEPARATOR_REGEX = "(?:[-–—~]|\\bto\\b|\\btill\\b)";

    // Pattern 1: Month Year - Month Year / Present (e.g. "Jan 2020 - Dec 2023", "March 2021 - Present")
    private static final Pattern MONTH_YEAR_RANGE_PATTERN = Pattern.compile(
            "\\b(" + MONTH_REGEX + "[.,]?\\s*" + YEAR_REGEX + ")\\s*" + SEPARATOR_REGEX + "\\s*(" + MONTH_REGEX + "[.,]?\\s*" + YEAR_REGEX + "|" + CURRENT_REGEX + ")\\b",
            Pattern.CASE_INSENSITIVE
    );

    // Pattern 2: Numeric MM/YYYY - MM/YYYY / Present (e.g. "03/2021 - 08/2023", "05/2020 - Present")
    private static final Pattern NUMERIC_DATE_RANGE_PATTERN = Pattern.compile(
            "\\b(\\d{1,2}[/-]" + YEAR_REGEX + ")\\s*" + SEPARATOR_REGEX + "\\s*(\\d{1,2}[/-]" + YEAR_REGEX + "|" + CURRENT_REGEX + ")\\b",
            Pattern.CASE_INSENSITIVE
    );

    // Pattern 3: Year - Year / Present (e.g. "2018 - 2022", "2020 - Present")
    private static final Pattern YEAR_RANGE_PATTERN = Pattern.compile(
            "\\b(" + YEAR_REGEX + ")\\s*" + SEPARATOR_REGEX + "\\s*(" + YEAR_REGEX + "|" + CURRENT_REGEX + ")\\b",
            Pattern.CASE_INSENSITIVE
    );

    // Pattern 4: Single ongoing marker (e.g. "Since Jan 2020", "Since 2021")
    private static final Pattern SINCE_PATTERN = Pattern.compile(
            "\\b(?:Since|From)\\s+(" + MONTH_REGEX + "[.,]?\\s*" + YEAR_REGEX + "|" + YEAR_REGEX + "|" + "\\d{1,2}[/-]" + YEAR_REGEX + ")\\b",
            Pattern.CASE_INSENSITIVE
    );

    public static class DateRangeResult {
        private final String rawDateRange;
        private final String startDate;
        private final String endDate;
        private final boolean isCurrent;
        private final boolean isAmbiguous;
        private final List<String> warnings;

        public DateRangeResult(String rawDateRange, String startDate, String endDate,
                               boolean isCurrent, boolean isAmbiguous, List<String> warnings) {
            this.rawDateRange = rawDateRange;
            this.startDate = startDate;
            this.endDate = endDate;
            this.isCurrent = isCurrent;
            this.isAmbiguous = isAmbiguous;
            this.warnings = warnings != null ? warnings : new ArrayList<>();
        }

        public String getRawDateRange() { return rawDateRange; }
        public String getStartDate() { return startDate; }
        public String getEndDate() { return endDate; }
        public boolean isCurrent() { return isCurrent; }
        public boolean isAmbiguous() { return isAmbiguous; }
        public List<String> getWarnings() { return warnings; }
    }

    public Optional<DateRangeResult> extractDateRange(String text) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }

        // Try Month-Year range first (highest precision)
        Matcher m1 = MONTH_YEAR_RANGE_PATTERN.matcher(text);
        if (m1.find()) {
            String raw = m1.group();
            String startPart = m1.group(1).trim();
            String endPart = m1.group(2).trim();
            return Optional.of(buildResult(raw, startPart, endPart));
        }

        // Try Numeric MM/YYYY range
        Matcher m2 = NUMERIC_DATE_RANGE_PATTERN.matcher(text);
        if (m2.find()) {
            String raw = m2.group();
            String startPart = m2.group(1).trim();
            String endPart = m2.group(2).trim();
            return Optional.of(buildResult(raw, startPart, endPart));
        }

        // Try Year-Year range
        Matcher m3 = YEAR_RANGE_PATTERN.matcher(text);
        if (m3.find()) {
            String raw = m3.group();
            String startPart = m3.group(1).trim();
            String endPart = m3.group(2).trim();
            return Optional.of(buildResult(raw, startPart, endPart));
        }

        // Try "Since [Date]" pattern
        Matcher m4 = SINCE_PATTERN.matcher(text);
        if (m4.find()) {
            String raw = m4.group();
            String startPart = m4.group(1).trim();
            return Optional.of(buildResult(raw, startPart, "Present"));
        }

        return Optional.empty();
    }

    private DateRangeResult buildResult(String raw, String startPart, String endPart) {
        List<String> warnings = new ArrayList<>();
        boolean isCurrent = isCurrentIndicator(endPart);
        String normStart = normalizeDateToken(startPart);
        String normEnd = isCurrent ? null : normalizeDateToken(endPart);

        boolean isAmbiguous = false;
        if (isAmbiguousFormat(startPart) || isAmbiguousFormat(endPart)) {
            isAmbiguous = true;
            warnings.add("Ambiguous date format (unclear day/month ordering): " + raw);
        }

        // Verify start <= end if both are present
        if (normStart != null && normEnd != null && normStart.compareTo(normEnd) > 0) {
            isAmbiguous = true;
            warnings.add("Contradictory date range: start date (" + normStart + ") is after end date (" + normEnd + ")");
        }

        return new DateRangeResult(raw, normStart, normEnd, isCurrent, isAmbiguous, warnings);
    }

    private boolean isCurrentIndicator(String text) {
        if (text == null) return false;
        String lower = text.trim().toLowerCase(Locale.ROOT);
        return lower.equals("present") || lower.equals("current") || lower.equals("till date")
                || lower.equals("to date") || lower.equals("ongoing") || lower.equals("now") || lower.equals("active");
    }

    private String normalizeDateToken(String token) {
        if (token == null || token.isBlank()) return null;
        token = token.trim();

        // 1. Check if token is just year: e.g. "2021"
        if (token.matches("^(?:19|20)\\d{2}$")) {
            return token;
        }

        // 2. Check if token is MM/YYYY or MM-YYYY
        Matcher numMatcher = Pattern.compile("^(\\d{1,2})[/-]((?:19|20)\\d{2})$").matcher(token);
        if (numMatcher.find()) {
            int month = Integer.parseInt(numMatcher.group(1));
            String year = numMatcher.group(2);
            if (month >= 1 && month <= 12) {
                return String.format("%s-%02d", year, month);
            }
            return year;
        }

        // 3. Check if token is Month Year: e.g. "Jan 2020", "December 2022"
        Matcher myMatcher = Pattern.compile("^(" + MONTH_REGEX + ")[.,]?\\s*((?:19|20)\\d{2})$", Pattern.CASE_INSENSITIVE).matcher(token);
        if (myMatcher.find()) {
            String monthName = myMatcher.group(1).toLowerCase(Locale.ROOT).replaceAll("[.,]", "");
            String year = myMatcher.group(2);
            String monthNum = MONTH_MAP.get(monthName);
            if (monthNum != null) {
                return year + "-" + monthNum;
            }
            return year;
        }

        return token;
    }

    private boolean isAmbiguousFormat(String token) {
        if (token == null) return false;
        // Check for ambiguous day/month order like "03/04/2021" where both parts are <= 12
        Matcher m = Pattern.compile("^(\\d{1,2})[/-](\\d{1,2})[/-]((?:19|20)\\d{2})$").matcher(token.trim());
        if (m.find()) {
            int p1 = Integer.parseInt(m.group(1));
            int p2 = Integer.parseInt(m.group(2));
            return p1 <= 12 && p2 <= 12;
        }
        return false;
    }
}

