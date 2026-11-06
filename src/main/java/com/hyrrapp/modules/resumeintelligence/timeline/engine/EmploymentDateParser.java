package com.hyrrapp.modules.resumeintelligence.timeline.engine;

import com.hyrrapp.modules.resumeintelligence.timeline.enums.DatePrecision;
import com.hyrrapp.modules.resumeintelligence.timeline.model.ParsedTimelineDate;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic date parser and precision classifier for employment timeline intelligence.
 */
@Component
public class EmploymentDateParser {

    private static final Map<String, Integer> MONTH_NAME_MAP = Map.ofEntries(
            Map.entry("jan", 1), Map.entry("january", 1),
            Map.entry("feb", 2), Map.entry("february", 2),
            Map.entry("mar", 3), Map.entry("march", 3),
            Map.entry("apr", 4), Map.entry("april", 4),
            Map.entry("may", 5),
            Map.entry("jun", 6), Map.entry("june", 6),
            Map.entry("jul", 7), Map.entry("july", 7),
            Map.entry("aug", 8), Map.entry("august", 8),
            Map.entry("sep", 9), Map.entry("sept", 9), Map.entry("september", 9),
            Map.entry("oct", 10), Map.entry("october", 10),
            Map.entry("nov", 11), Map.entry("november", 11),
            Map.entry("dec", 12), Map.entry("december", 12)
    );

    private static final Pattern PRESENT_PATTERN = Pattern.compile(
            "^(?:present|current|now|ongoing|till date|to date|active)$",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern ISO_DATE_PATTERN = Pattern.compile(
            "^((?:19|20)\\d{2})-(\\d{2})-(\\d{2})$"
    );

    private static final Pattern YEAR_MONTH_DASH_PATTERN = Pattern.compile(
            "^((?:19|20)\\d{2})-(\\d{1,2})$"
    );

    private static final Pattern MONTH_YEAR_SLASH_PATTERN = Pattern.compile(
            "^(\\d{1,2})[/-]((?:19|20)\\d{2})$"
    );

    private static final Pattern AMBIGUOUS_DATE_PATTERN = Pattern.compile(
            "^(\\d{1,2})[/-](\\d{1,2})[/-]((?:19|20)\\d{2})$"
    );

    private static final Pattern MONTH_NAME_YEAR_PATTERN = Pattern.compile(
            "^([a-zA-Z]{3,9})[.,]?\\s*((?:19|20)\\d{2})$"
    );

    private static final Pattern YEAR_ONLY_PATTERN = Pattern.compile(
            "^((?:19|20)\\d{2})$"
    );

    /**
     * Parses a date string into a structured ParsedTimelineDate.
     *
     * @param dateText      Raw date text or normalized date token
     * @param isEndDate     Whether this date represents the end of an interval
     * @param isCurrentFlag Flag indicating whether the position was marked current
     * @param referenceDate Reference date for resolving "Present" (defaults to today if null)
     * @return Deterministically parsed and classified ParsedTimelineDate
     */
    public ParsedTimelineDate parseDate(String dateText, boolean isEndDate, boolean isCurrentFlag, LocalDate referenceDate) {
        LocalDate ref = referenceDate != null ? referenceDate : LocalDate.now();

        if (dateText == null || dateText.isBlank()) {
            if (isEndDate && isCurrentFlag) {
                return ParsedTimelineDate.present(ref, "Present");
            }
            return ParsedTimelineDate.missing(dateText);
        }

        String trimmed = dateText.trim();

        // 1. Check for "Present" / "Current" indicator
        if (PRESENT_PATTERN.matcher(trimmed).matches() || (isEndDate && isCurrentFlag && trimmed.equalsIgnoreCase("present"))) {
            return ParsedTimelineDate.present(ref, trimmed);
        }

        // 2. Ambiguous Date Check (e.g. 03/04/2021 where day and month are both <= 12)
        Matcher ambMatcher = AMBIGUOUS_DATE_PATTERN.matcher(trimmed);
        if (ambMatcher.matches()) {
            int p1 = Integer.parseInt(ambMatcher.group(1));
            int p2 = Integer.parseInt(ambMatcher.group(2));
            int year = Integer.parseInt(ambMatcher.group(3));

            if (p1 >= 1 && p1 <= 12 && p2 >= 1 && p2 <= 12) {
                // Ambiguous between MM/DD/YYYY and DD/MM/YYYY
                LocalDate assumed = LocalDate.of(year, p1, 1);
                return ParsedTimelineDate.ambiguous(
                        trimmed,
                        assumed,
                        "Ambiguous date format (cannot deterministically distinguish MM/DD/YYYY from DD/MM/YYYY): " + trimmed
                );
            } else if (p1 >= 1 && p1 <= 12 && p2 > 12 && p2 <= 31) {
                // MM/DD/YYYY format
                return ParsedTimelineDate.builder()
                        .rawText(trimmed)
                        .date(LocalDate.of(year, p1, p2))
                        .precision(DatePrecision.FULL_DATE)
                        .isCurrent(false)
                        .isAmbiguous(false)
                        .validationMessage("Resolved MM/DD/YYYY full date")
                        .build();
            } else if (p2 >= 1 && p2 <= 12 && p1 > 12 && p1 <= 31) {
                // DD/MM/YYYY format
                return ParsedTimelineDate.builder()
                        .rawText(trimmed)
                        .date(LocalDate.of(year, p2, p1))
                        .precision(DatePrecision.FULL_DATE)
                        .isCurrent(false)
                        .isAmbiguous(false)
                        .validationMessage("Resolved DD/MM/YYYY full date")
                        .build();
            } else {
                return ParsedTimelineDate.invalid(trimmed, "Out-of-range date values: " + trimmed);
            }
        }

        // 3. ISO Full Date: YYYY-MM-DD
        Matcher isoMatcher = ISO_DATE_PATTERN.matcher(trimmed);
        if (isoMatcher.matches()) {
            try {
                int year = Integer.parseInt(isoMatcher.group(1));
                int month = Integer.parseInt(isoMatcher.group(2));
                int day = Integer.parseInt(isoMatcher.group(3));
                LocalDate parsed = LocalDate.of(year, month, day);
                return ParsedTimelineDate.builder()
                        .rawText(trimmed)
                        .date(parsed)
                        .precision(DatePrecision.FULL_DATE)
                        .isCurrent(false)
                        .isAmbiguous(false)
                        .validationMessage("Resolved ISO full date")
                        .build();
            } catch (Exception e) {
                return ParsedTimelineDate.invalid(trimmed, "Invalid ISO date: " + trimmed);
            }
        }

        // 4. YYYY-MM
        Matcher ymMatcher = YEAR_MONTH_DASH_PATTERN.matcher(trimmed);
        if (ymMatcher.matches()) {
            int year = Integer.parseInt(ymMatcher.group(1));
            int month = Integer.parseInt(ymMatcher.group(2));
            if (month >= 1 && month <= 12) {
                LocalDate date = LocalDate.of(year, month, 1);
                return ParsedTimelineDate.builder()
                        .rawText(trimmed)
                        .date(date)
                        .precision(DatePrecision.YEAR_MONTH)
                        .isCurrent(false)
                        .isAmbiguous(false)
                        .validationMessage("Resolved Year-Month precision")
                        .build();
            } else {
                return ParsedTimelineDate.invalid(trimmed, "Month out of range (1-12): " + month);
            }
        }

        // 5. MM/YYYY or M/YYYY
        Matcher slashMatcher = MONTH_YEAR_SLASH_PATTERN.matcher(trimmed);
        if (slashMatcher.matches()) {
            int month = Integer.parseInt(slashMatcher.group(1));
            int year = Integer.parseInt(slashMatcher.group(2));
            if (month >= 1 && month <= 12) {
                LocalDate date = LocalDate.of(year, month, 1);
                return ParsedTimelineDate.builder()
                        .rawText(trimmed)
                        .date(date)
                        .precision(DatePrecision.YEAR_MONTH)
                        .isCurrent(false)
                        .isAmbiguous(false)
                        .validationMessage("Resolved Month/Year precision")
                        .build();
            } else {
                return ParsedTimelineDate.invalid(trimmed, "Month out of range (1-12): " + month);
            }
        }

        // 6. Month Name + Year: e.g. "January 2021", "Mar 2022"
        Matcher nameMatcher = MONTH_NAME_YEAR_PATTERN.matcher(trimmed);
        if (nameMatcher.matches()) {
            String mName = nameMatcher.group(1).toLowerCase(Locale.ROOT);
            int year = Integer.parseInt(nameMatcher.group(2));
            Integer mNum = MONTH_NAME_MAP.get(mName);
            if (mNum != null) {
                LocalDate date = LocalDate.of(year, mNum, 1);
                return ParsedTimelineDate.builder()
                        .rawText(trimmed)
                        .date(date)
                        .precision(DatePrecision.YEAR_MONTH)
                        .isCurrent(false)
                        .isAmbiguous(false)
                        .validationMessage("Resolved named Month-Year precision")
                        .build();
            }
        }

        // 7. Year Only: YYYY
        Matcher yearMatcher = YEAR_ONLY_PATTERN.matcher(trimmed);
        if (yearMatcher.matches()) {
            int year = Integer.parseInt(yearMatcher.group(1));
            LocalDate date = LocalDate.of(year, 1, 1);
            return ParsedTimelineDate.builder()
                    .rawText(trimmed)
                    .date(date)
                    .precision(DatePrecision.YEAR_ONLY)
                    .isCurrent(false)
                    .isAmbiguous(false)
                    .validationMessage("Year-only precision: duration is estimated on year boundaries")
                    .build();
        }

        return ParsedTimelineDate.invalid(trimmed, "Unrecognized date format: " + trimmed);
    }
}

