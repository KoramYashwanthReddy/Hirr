package com.hyrrapp.modules.billing.domain.model;

import com.hyrrapp.modules.billing.domain.exception.InvalidDomainInvariantException;
import com.hyrrapp.modules.billing.entity.BillingInterval;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/**
 * Immutable Value Object representing a subscription billing period.
 */
public final class BillingPeriod implements Serializable {

    private static final long serialVersionUID = 1L;

    private final LocalDateTime startDate;
    private final LocalDateTime endDate;

    private BillingPeriod(LocalDateTime startDate, LocalDateTime endDate) {
        if (startDate == null) {
            throw new InvalidDomainInvariantException("Billing period start date cannot be null");
        }
        if (endDate == null) {
            throw new InvalidDomainInvariantException("Billing period end date cannot be null");
        }
        if (endDate.isBefore(startDate)) {
            throw new InvalidDomainInvariantException("Billing period end date (" + endDate + ") cannot precede start date (" + startDate + ")");
        }
        this.startDate = startDate;
        this.endDate = endDate;
    }

    public static BillingPeriod of(LocalDateTime startDate, LocalDateTime endDate) {
        return new BillingPeriod(startDate, endDate);
    }

    public static BillingPeriod startingNow(BillingInterval interval) {
        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = calculateNextEnd(start, interval);
        return new BillingPeriod(start, end);
    }

    public static BillingPeriod fromStart(LocalDateTime start, BillingInterval interval) {
        return new BillingPeriod(start, calculateNextEnd(start, interval));
    }

    public LocalDateTime getStartDate() {
        return startDate;
    }

    public LocalDateTime getEndDate() {
        return endDate;
    }

    public boolean isCurrent(LocalDateTime at) {
        if (at == null) return false;
        return !at.isBefore(startDate) && !at.isAfter(endDate);
    }

    public boolean isExpired(LocalDateTime at) {
        if (at == null) return false;
        return at.isAfter(endDate);
    }

    public long durationDays() {
        return ChronoUnit.DAYS.between(startDate, endDate);
    }

    public BillingPeriod nextPeriod(BillingInterval interval) {
        LocalDateTime nextStart = this.endDate;
        LocalDateTime nextEnd = calculateNextEnd(nextStart, interval);
        return new BillingPeriod(nextStart, nextEnd);
    }

    public BillingPeriod nextPeriod(int anchorDay, com.hyrrapp.modules.billing.domain.model.BillingIntervalUnit unit, int count) {
        LocalDateTime nextStart = this.endDate;
        LocalDateTime nextEnd = (new com.hyrrapp.modules.billing.domain.service.BillingScheduleCalculator())
                .calculateNextPeriodEnd(nextStart, anchorDay, unit, count);
        return new BillingPeriod(nextStart, nextEnd);
    }

    private static LocalDateTime calculateNextEnd(LocalDateTime from, BillingInterval interval) {
        if (interval == null) return from.plusMonths(1);
        if (interval.getUnit() != null && interval.getCount() > 0) {
            return (new com.hyrrapp.modules.billing.domain.service.BillingScheduleCalculator())
                    .calculateNextPeriodEnd(from, from.getDayOfMonth(), interval.getUnit(), interval.getCount());
        }
        return switch (interval) {
            case ANNUAL -> from.plusYears(1);
            case QUARTERLY -> from.plusMonths(3);
            case MONTHLY -> from.plusMonths(1);
            default -> from.plusMonths(1);
        };
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        BillingPeriod that = (BillingPeriod) o;
        return Objects.equals(startDate, that.startDate) && Objects.equals(endDate, that.endDate);
    }

    @Override
    public int hashCode() {
        return Objects.hash(startDate, endDate);
    }

    @Override
    public String toString() {
        return "[" + startDate + " to " + endDate + "]";
    }
}
