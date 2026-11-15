package com.hyrrapp.modules.support.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnalyticsFilterRequest {

    private String preset; // TODAY, YESTERDAY, LAST_7_DAYS, LAST_30_DAYS, THIS_MONTH, LAST_MONTH, ALL_TIME, CUSTOM
    private Instant startDate;
    private Instant endDate;
    private String status;
    private String priority;
    private String category;
    private String channel;
    private String companyId;
    private String timezone; // e.g. "UTC" or "America/New_York"
    private String interval; // HOURLY, DAILY, WEEKLY, MONTHLY
    private Integer page;
    private Integer size;

    public ZoneId resolveZoneId() {
        if (timezone == null || timezone.isBlank()) {
            return ZoneOffset.UTC;
        }
        try {
            return ZoneId.of(timezone.trim());
        } catch (Exception e) {
            return ZoneOffset.UTC;
        }
    }

    public TimeRange resolveTimeRange() {
        ZoneId zone = resolveZoneId();
        Instant now = Instant.now();

        if (preset != null && !preset.isBlank() && !"CUSTOM".equalsIgnoreCase(preset)) {
            String p = preset.trim().toUpperCase();
            LocalDate today = LocalDate.now(zone);
            switch (p) {
                case "TODAY":
                    Instant startToday = today.atStartOfDay(zone).toInstant();
                    return new TimeRange(startToday, now);
                case "YESTERDAY":
                    LocalDate yest = today.minusDays(1);
                    Instant startYest = yest.atStartOfDay(zone).toInstant();
                    Instant endYest = today.atStartOfDay(zone).toInstant().minusMillis(1);
                    return new TimeRange(startYest, endYest);
                case "LAST_7_DAYS":
                    return new TimeRange(now.minus(7, ChronoUnit.DAYS), now);
                case "LAST_30_DAYS":
                    return new TimeRange(now.minus(30, ChronoUnit.DAYS), now);
                case "THIS_MONTH":
                    LocalDate firstOfThisMonth = today.withDayOfMonth(1);
                    return new TimeRange(firstOfThisMonth.atStartOfDay(zone).toInstant(), now);
                case "LAST_MONTH":
                    LocalDate firstOfLastMonth = today.minusMonths(1).withDayOfMonth(1);
                    LocalDate firstOfCurrMonth = today.withDayOfMonth(1);
                    return new TimeRange(firstOfLastMonth.atStartOfDay(zone).toInstant(),
                            firstOfCurrMonth.atStartOfDay(zone).toInstant().minusMillis(1));
                case "ALL_TIME":
                    return new TimeRange(Instant.EPOCH, now);
                default:
                    return new TimeRange(now.minus(30, ChronoUnit.DAYS), now);
            }
        }

        Instant start = (startDate != null) ? startDate : now.minus(30, ChronoUnit.DAYS);
        Instant end = (endDate != null) ? endDate : now;
        return new TimeRange(start, end);
    }

    @Data
    @AllArgsConstructor
    public static class TimeRange {
        private Instant start;
        private Instant end;
    }
}

