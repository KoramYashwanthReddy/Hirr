package com.hyrrapp.modules.support.analytics.bi.dto;

import com.hyrrapp.common.exception.BadRequestException;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.*;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BiAnalyticsFilterRequest {

    private String preset; // LAST_24_HOURS, LAST_7_DAYS, LAST_30_DAYS, LAST_90_DAYS, CUSTOM
    private String startDate;
    private String endDate;
    @Builder.Default
    private String timezone = "UTC";
    @Builder.Default
    private String interval = "DAY"; // DAY, WEEK, MONTH
    @Builder.Default
    private String dashboardRole = "COMPANY_OWNER_ADMIN"; // AGENT, TEAM_LEAD_MANAGER, COMPANY_OWNER_ADMIN, PLATFORM_ADMIN

    private String companyId;
    private String departmentId;
    private String queueId;
    private Long agentId;
    private String priority;
    private String category;
    private String status;
    private String channel;
    private String slaPolicyId;

    @Builder.Default
    private boolean comparePreviousPeriod = true;

    @Builder.Default
    private int page = 0;

    @Builder.Default
    private int size = 25;

    @Data
    @AllArgsConstructor
    public static class ResolvedTimeWindows {
        private Instant currentStart;
        private Instant currentEnd;
        private Instant previousStart;
        private Instant previousEnd;
        private ZoneId zoneId;
        private long durationSeconds;
    }

    public ZoneId resolveZoneId() {
        if (timezone == null || timezone.isBlank()) {
            return ZoneOffset.UTC;
        }
        try {
            return ZoneId.of(timezone.trim());
        } catch (Exception e) {
            throw new BadRequestException("Invalid timezone identifier: " + timezone);
        }
    }

    public ResolvedTimeWindows resolveTimeWindows() {
        ZoneId zone = resolveZoneId();
        Instant now = Instant.now();
        Instant start;
        Instant end;

        if (startDate != null && !startDate.isBlank() && endDate != null && !endDate.isBlank()) {
            start = parseFlexibleInstant(startDate.trim(), zone, true);
            end = parseFlexibleInstant(endDate.trim(), zone, false);
        } else {
            String effectivePreset = (preset != null && !preset.isBlank()) ? preset.trim().toUpperCase() : "LAST_30_DAYS";
            end = now;
            switch (effectivePreset) {
                case "LAST_24_HOURS" -> start = now.minus(1, ChronoUnit.DAYS);
                case "LAST_7_DAYS" -> start = now.minus(7, ChronoUnit.DAYS);
                case "LAST_90_DAYS" -> start = now.minus(90, ChronoUnit.DAYS);
                case "LAST_30_DAYS", "CUSTOM" -> start = now.minus(30, ChronoUnit.DAYS);
                default -> throw new BadRequestException("Unsupported date range preset: " + effectivePreset);
            }
        }

        if (start.isAfter(end)) {
            throw new BadRequestException("Invalid date range: startDate must not be after endDate.");
        }

        long days = ChronoUnit.DAYS.between(start, end);
        if (days > 366) {
            throw new BadRequestException("Date range exceeds maximum permitted analytics window of 366 days (" + days + " days requested).");
        }

        long durationSeconds = Math.max(60L, ChronoUnit.SECONDS.between(start, end));
        Instant prevEnd = start.minusSeconds(1);
        Instant prevStart = prevEnd.minusSeconds(durationSeconds);

        return new ResolvedTimeWindows(start, end, prevStart, prevEnd, zone, durationSeconds);
    }

    private Instant parseFlexibleInstant(String raw, ZoneId zone, boolean startOfDay) {
        try {
            return Instant.parse(raw);
        } catch (DateTimeParseException ignored) {
        }
        try {
            LocalDateTime ldt = LocalDateTime.parse(raw);
            return ldt.atZone(zone).toInstant();
        } catch (DateTimeParseException ignored) {
        }
        try {
            LocalDate ld = LocalDate.parse(raw);
            if (startOfDay) {
                return ld.atStartOfDay(zone).toInstant();
            } else {
                return ld.atTime(23, 59, 59).atZone(zone).toInstant();
            }
        } catch (DateTimeParseException e) {
            throw new BadRequestException("Invalid date format: " + raw + ". Expected ISO-8601 date or timestamp.");
        }
    }
}

