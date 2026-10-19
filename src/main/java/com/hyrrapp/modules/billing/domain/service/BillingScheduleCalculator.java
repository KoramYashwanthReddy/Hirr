package com.hyrrapp.modules.billing.domain.service;

import com.hyrrapp.modules.billing.domain.exception.InvalidDomainInvariantException;
import com.hyrrapp.modules.billing.domain.model.BillingIntervalUnit;
import com.hyrrapp.modules.billing.domain.model.BillingScheduleConfiguration;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * Deterministic calendar-aware calculation engine for flexible billing intervals and schedules.
 * Implements the HirrApp Month-End Snap and Anchor Day Preservation policy to eliminate period drift.
 */
@Slf4j
@Component
public class BillingScheduleCalculator {

    public static final ZoneId UTC_ZONE = ZoneOffset.UTC;

    /**
     * Calculates the subsequent period boundary starting from `from`, strictly preserving the `anchorDay`.
     *
     * @param from       The beginning of the period or current boundary
     * @param anchorDay  The original anchor day of the subscription (1-31)
     * @param unit       The billing interval unit (DAY, WEEK, MONTH, YEAR)
     * @param count      The number of interval units
     * @return The calculated next boundary date-time
     */
    public LocalDateTime calculateNextPeriodEnd(LocalDateTime from, int anchorDay, BillingIntervalUnit unit, int count) {
        if (from == null) {
            throw new InvalidDomainInvariantException("Start date cannot be null for period calculation");
        }
        if (unit == null) {
            throw new InvalidDomainInvariantException("Billing interval unit cannot be null");
        }
        if (count <= 0) {
            throw new InvalidDomainInvariantException("Interval count must be greater than zero. Provided: " + count);
        }

        int normalizedAnchorDay = Math.max(1, Math.min(31, anchorDay));

        return switch (unit) {
            case DAY -> from.plusDays(count);
            case WEEK -> from.plusWeeks(count);
            case MONTH -> calculateMonthEndBoundary(from, normalizedAnchorDay, count);
            case YEAR -> calculateYearEndBoundary(from, normalizedAnchorDay, count);
        };
    }

    /**
     * Overload accepting BillingScheduleConfiguration.
     */
    public LocalDateTime calculateNextPeriodEnd(LocalDateTime from, int anchorDay, BillingScheduleConfiguration config) {
        if (config == null) {
            throw new InvalidDomainInvariantException("Billing schedule configuration cannot be null");
        }
        return calculateNextPeriodEnd(from, anchorDay, config.getUnit(), config.getCount());
    }

    /**
     * Calculates the first paid period start and end following a trial expiration.
     */
    public LocalDateTime calculateFirstPeriodEndAfterTrial(LocalDateTime trialExpiration, int anchorDay, BillingScheduleConfiguration config) {
        if (trialExpiration == null) {
            throw new InvalidDomainInvariantException("Trial expiration date cannot be null");
        }
        int effectiveAnchorDay = (anchorDay > 0) ? anchorDay : trialExpiration.getDayOfMonth();
        return calculateNextPeriodEnd(trialExpiration, effectiveAnchorDay, config);
    }

    /**
     * Determines whether a renewal is due as of a specific evaluation point in UTC.
     */
    public boolean isRenewalDue(LocalDateTime nextBillingDate, LocalDateTime asOfUtc) {
        if (nextBillingDate == null || asOfUtc == null) {
            return false;
        }
        return !nextBillingDate.isAfter(asOfUtc);
    }

    /**
     * Month-End Snap / Anchor Day Preservation Policy:
     * When advancing by k months, the target month's length is checked.
     * The day is set to min(anchorDay, targetMonthLength).
     * If anchorDay was 31 and target month is Feb (28/29), day snaps to 28/29.
     * When next month is evaluated (March), anchorDay 31 is restored (day = 31), preventing cumulative drift.
     */
    private LocalDateTime calculateMonthEndBoundary(LocalDateTime from, int anchorDay, int monthCount) {
        LocalDate baseDate = LocalDate.of(from.getYear(), from.getMonth(), 1).plusMonths(monthCount);
        int maxDayInTargetMonth = baseDate.lengthOfMonth();
        int targetDay = Math.min(anchorDay, maxDayInTargetMonth);
        LocalDate targetLocalDate = baseDate.withDayOfMonth(targetDay);
        return LocalDateTime.of(targetLocalDate, from.toLocalTime());
    }

    /**
     * Annual Leap-Year Anchor Day Preservation Policy:
     * When advancing by k years, if anchorDay is 29 and month is February:
     * Non-leap years resolve to Feb 28.
     * Leap years resolve to Feb 29.
     */
    private LocalDateTime calculateYearEndBoundary(LocalDateTime from, int anchorDay, int yearCount) {
        LocalDate baseDate = LocalDate.of(from.getYear(), from.getMonth(), 1).plusYears(yearCount);
        int maxDayInTargetMonth = baseDate.lengthOfMonth();
        int targetDay = Math.min(anchorDay, maxDayInTargetMonth);
        LocalDate targetLocalDate = baseDate.withDayOfMonth(targetDay);
        return LocalDateTime.of(targetLocalDate, from.toLocalTime());
    }
}
