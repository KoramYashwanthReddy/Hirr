package com.hyrrapp.search.eligibility;

import lombok.Builder;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.*;

/**
 * Robust date interval calculation engine for candidate employment histories (Module 67).
 * <p>
 * Handles monthly date intervals, current employment, missing dates, negative durations,
 * and merges overlapping periods to prevent double-counting simultaneous employments.
 */
@Slf4j
@Component
public class EmploymentIntervalMerger {

    @Data
    @Builder
    public static class ExperienceCalculationResult {
        private int totalMonths;
        private double totalYears;
        private int relevantMonths;
        private double relevantYears;
        private boolean overlappingPeriodsDetected;
        private int deduplicatedMonths;
        private int validPeriodCount;
        private int missingDateCount;
    }

    private static class MonthInterval implements Comparable<MonthInterval> {
        int start; // (year * 12) + month
        int end;

        MonthInterval(int start, int end) {
            this.start = start;
            this.end = Math.max(start, end);
        }

        int getDurationMonths() {
            return (end - start) + 1;
        }

        @Override
        public int compareTo(MonthInterval o) {
            if (this.start != o.start) {
                return Integer.compare(this.start, o.start);
            }
            return Integer.compare(this.end, o.end);
        }
    }

    /**
     * Calculates total and relevant professional experience from employment history records.
     */
    public ExperienceCalculationResult calculateExperience(
            List<EmploymentPeriodDto> periods,
            String relevantDomain,
            LocalDate referenceDate
    ) {
        if (referenceDate == null) {
            referenceDate = LocalDate.now();
        }

        int currentYear = referenceDate.getYear();
        int currentMonth = referenceDate.getMonthValue();
        int currentMonthIndex = (currentYear * 12) + currentMonth;

        if (periods == null || periods.isEmpty()) {
            return ExperienceCalculationResult.builder()
                    .totalMonths(0)
                    .totalYears(0.0)
                    .relevantMonths(0)
                    .relevantYears(0.0)
                    .overlappingPeriodsDetected(false)
                    .deduplicatedMonths(0)
                    .validPeriodCount(0)
                    .missingDateCount(0)
                    .build();
        }

        List<MonthInterval> totalIntervals = new ArrayList<>();
        List<MonthInterval> relevantIntervals = new ArrayList<>();
        int rawTotalMonths = 0;
        int validPeriodCount = 0;
        int missingDateCount = 0;

        for (EmploymentPeriodDto period : periods) {
            if (period.getStartYear() == null || period.getStartYear() <= 1970 || period.getStartYear() > currentYear + 1) {
                missingDateCount++;
                continue; // Missing or invalid start year
            }

            int startMonth = (period.getStartMonth() != null && period.getStartMonth() >= 1 && period.getStartMonth() <= 12)
                    ? period.getStartMonth() : 1;

            int startIndex = (period.getStartYear() * 12) + startMonth;

            int endIndex;
            if (Boolean.TRUE.equals(period.getCurrentlyWorking()) || period.getEndYear() == null) {
                endIndex = currentMonthIndex;
            } else {
                int endMonth = (period.getEndMonth() != null && period.getEndMonth() >= 1 && period.getEndMonth() <= 12)
                        ? period.getEndMonth() : 12;
                endIndex = (period.getEndYear() * 12) + endMonth;
            }

            // Guard against negative durations or forward dates exceeding current month
            if (endIndex < startIndex) {
                continue; // Malformed / negative duration
            }
            if (endIndex > currentMonthIndex) {
                endIndex = currentMonthIndex;
            }

            MonthInterval interval = new MonthInterval(startIndex, endIndex);
            totalIntervals.add(interval);
            rawTotalMonths += interval.getDurationMonths();
            validPeriodCount++;

            // Evaluate relevance
            if (isPeriodRelevant(period, relevantDomain)) {
                relevantIntervals.add(new MonthInterval(startIndex, endIndex));
            }
        }

        // Merge total intervals
        List<MonthInterval> mergedTotal = mergeIntervals(totalIntervals);
        int mergedTotalMonths = mergedTotal.stream().mapToInt(MonthInterval::getDurationMonths).sum();
        int deduplicatedMonths = Math.max(0, rawTotalMonths - mergedTotalMonths);
        boolean overlappingDetected = deduplicatedMonths > 0;

        // Merge relevant intervals
        List<MonthInterval> mergedRelevant = mergeIntervals(relevantIntervals);
        int mergedRelevantMonths = mergedRelevant.stream().mapToInt(MonthInterval::getDurationMonths).sum();

        double totalYears = Math.round((mergedTotalMonths / 12.0) * 10.0) / 10.0;
        double relevantYears = Math.round((mergedRelevantMonths / 12.0) * 10.0) / 10.0;

        return ExperienceCalculationResult.builder()
                .totalMonths(mergedTotalMonths)
                .totalYears(totalYears)
                .relevantMonths(mergedRelevantMonths)
                .relevantYears(relevantYears)
                .overlappingPeriodsDetected(overlappingDetected)
                .deduplicatedMonths(deduplicatedMonths)
                .validPeriodCount(validPeriodCount)
                .missingDateCount(missingDateCount)
                .build();
    }

    private List<MonthInterval> mergeIntervals(List<MonthInterval> intervals) {
        if (intervals.isEmpty()) return Collections.emptyList();

        Collections.sort(intervals);
        List<MonthInterval> merged = new ArrayList<>();

        MonthInterval current = intervals.get(0);
        for (int i = 1; i < intervals.size(); i++) {
            MonthInterval next = intervals.get(i);
            if (next.start <= current.end) {
                // Overlap detected: extend current interval
                current.end = Math.max(current.end, next.end);
            } else {
                merged.add(current);
                current = next;
            }
        }
        merged.add(current);
        return merged;
    }

    private boolean isPeriodRelevant(EmploymentPeriodDto period, String relevantDomain) {
        if (relevantDomain == null || relevantDomain.isBlank()) {
            return true; // No domain filter; all professional experience is evaluated
        }

        String search = relevantDomain.toLowerCase(Locale.ROOT);
        String[] keywords = search.split("[\\s,;/]+");

        // Check title
        if (period.getTitle() != null) {
            String titleLower = period.getTitle().toLowerCase(Locale.ROOT);
            for (String kw : keywords) {
                if (!kw.isBlank() && titleLower.contains(kw)) return true;
            }
        }

        // Check description
        if (period.getDescription() != null) {
            String descLower = period.getDescription().toLowerCase(Locale.ROOT);
            for (String kw : keywords) {
                if (!kw.isBlank() && descLower.contains(kw)) return true;
            }
        }

        // Check skills used
        if (period.getSkillsUsed() != null) {
            for (String skill : period.getSkillsUsed()) {
                String skillLower = skill.toLowerCase(Locale.ROOT);
                for (String kw : keywords) {
                    if (!kw.isBlank() && skillLower.contains(kw)) return true;
                }
            }
        }

        return false;
    }
}

