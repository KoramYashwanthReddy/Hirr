package com.hyrrapp.modules.company.service;

import com.hyrrapp.modules.company.entity.VerificationSlaDurationType;
import com.hyrrapp.modules.company.entity.VerificationSlaStatus;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDateTime;

@Component
public class VerificationSlaCalculator {

    public LocalDateTime calculateDeadline(
            LocalDateTime startTime,
            int targetDurationHours,
            VerificationSlaDurationType durationType,
            int businessStart,
            int businessEnd) {

        if (startTime == null) {
            startTime = LocalDateTime.now();
        }
        if (targetDurationHours <= 0) {
            targetDurationHours = 1;
        }

        if (durationType == null || durationType == VerificationSlaDurationType.CALENDAR_HOURS) {
            return startTime.plusHours(targetDurationHours);
        }

        // BUSINESS_HOURS calculation
        if (businessStart < 0 || businessStart >= 24) businessStart = 9;
        if (businessEnd <= businessStart || businessEnd > 24) businessEnd = 18;

        LocalDateTime current = startTime;

        // If starting on weekend, advance to Monday at businessStart
        current = adjustToNextBusinessHour(current, businessStart, businessEnd);

        int remainingHours = targetDurationHours;
        while (remainingHours > 0) {
            int currentHour = current.getHour();
            int hoursAvailableToday = businessEnd - currentHour;

            if (remainingHours <= hoursAvailableToday) {
                current = current.plusHours(remainingHours);
                remainingHours = 0;
            } else {
                remainingHours -= hoursAvailableToday;
                // Move to next business day at businessStart
                current = current.plusDays(1).withHour(businessStart).withMinute(current.getMinute()).withSecond(0).withNano(0);
                current = adjustToNextBusinessHour(current, businessStart, businessEnd);
            }
        }

        return current;
    }

    private LocalDateTime adjustToNextBusinessHour(LocalDateTime dt, int businessStart, int businessEnd) {
        while (isWeekend(dt.getDayOfWeek())) {
            dt = dt.plusDays(1).withHour(businessStart).withMinute(0).withSecond(0).withNano(0);
        }
        if (dt.getHour() < businessStart) {
            dt = dt.withHour(businessStart).withMinute(0).withSecond(0).withNano(0);
        } else if (dt.getHour() >= businessEnd) {
            dt = dt.plusDays(1).withHour(businessStart).withMinute(0).withSecond(0).withNano(0);
            while (isWeekend(dt.getDayOfWeek())) {
                dt = dt.plusDays(1).withHour(businessStart).withMinute(0).withSecond(0).withNano(0);
            }
        }
        return dt;
    }

    private boolean isWeekend(DayOfWeek dayOfWeek) {
        return dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY;
    }

    public long calculateRemainingMinutes(LocalDateTime now, LocalDateTime deadline) {
        if (now == null || deadline == null) return 0L;
        long minutes = Duration.between(now, deadline).toMinutes();
        return Math.max(0L, minutes);
    }

    public long calculateOverdueMinutes(LocalDateTime now, LocalDateTime deadline) {
        if (now == null || deadline == null) return 0L;
        if (now.isAfter(deadline)) {
            return Duration.between(deadline, now).toMinutes();
        }
        return 0L;
    }

    public VerificationSlaStatus determineStatus(
            LocalDateTime now,
            LocalDateTime deadline,
            int reminderThresholdHours,
            boolean isCompleted,
            boolean isPaused,
            boolean isEscalated) {

        if (isCompleted) {
            return VerificationSlaStatus.COMPLETED;
        }
        if (isPaused) {
            return VerificationSlaStatus.PAUSED;
        }
        if (isEscalated) {
            return VerificationSlaStatus.ESCALATED;
        }
        if (now == null || deadline == null) {
            return VerificationSlaStatus.ON_TRACK;
        }
        if (!now.isBefore(deadline)) {
            return VerificationSlaStatus.OVERDUE;
        }

        long remainingMinutes = Duration.between(now, deadline).toMinutes();
        long reminderThresholdMinutes = reminderThresholdHours * 60L;

        if (remainingMinutes <= reminderThresholdMinutes) {
            return VerificationSlaStatus.APPROACHING_DEADLINE;
        }

        return VerificationSlaStatus.ON_TRACK;
    }

    public LocalDateTime calculateDeadline(LocalDateTime startTime, com.hyrrapp.modules.company.entity.VerificationSlaPolicy policy) {
        if (policy == null) {
            return calculateDeadline(startTime, 48, VerificationSlaDurationType.CALENDAR_HOURS, 9, 18);
        }
        return calculateDeadline(startTime, policy.getTargetDurationHours(), policy.getDurationType(), policy.getBusinessHoursStart(), policy.getBusinessHoursEnd());
    }

    public String formatDuration(long minutes) {
        if (minutes <= 0) return "0m";
        long days = minutes / (24 * 60);
        long hours = (minutes % (24 * 60)) / 60;
        long mins = minutes % 60;
        if (days > 0) {
            return days + "d" + (hours > 0 ? " " + hours + "h" : "");
        } else if (hours > 0) {
            return hours + "h" + (mins > 0 ? " " + mins + "m" : "");
        } else {
            return mins + "m";
        }
    }
}
