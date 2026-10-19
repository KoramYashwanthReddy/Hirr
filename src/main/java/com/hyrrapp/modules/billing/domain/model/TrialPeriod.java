package com.hyrrapp.modules.billing.domain.model;

import com.hyrrapp.modules.billing.domain.exception.InvalidDomainInvariantException;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Immutable Value Object representing a trial period for a subscription.
 */
public final class TrialPeriod implements Serializable {

    private static final long serialVersionUID = 1L;
    private static final TrialPeriod NO_TRIAL = new TrialPeriod(null, null, 0);

    private final LocalDateTime startDate;
    private final LocalDateTime endDate;
    private final int durationDays;

    private TrialPeriod(LocalDateTime startDate, LocalDateTime endDate, int durationDays) {
        if (durationDays < 0) {
            throw new InvalidDomainInvariantException("Trial duration cannot be negative: " + durationDays);
        }
        if (startDate != null && endDate != null && endDate.isBefore(startDate)) {
            throw new InvalidDomainInvariantException("Trial end date (" + endDate + ") cannot precede start date (" + startDate + ")");
        }
        if (durationDays > 0 && (startDate == null || endDate == null)) {
            throw new InvalidDomainInvariantException("Trial start and end dates cannot be null when trial duration > 0");
        }
        this.startDate = startDate;
        this.endDate = endDate;
        this.durationDays = durationDays;
    }

    public static TrialPeriod none() {
        return NO_TRIAL;
    }

    public static TrialPeriod of(LocalDateTime startDate, int durationDays) {
        if (durationDays <= 0) return NO_TRIAL;
        if (startDate == null) {
            throw new InvalidDomainInvariantException("Trial start date cannot be null");
        }
        LocalDateTime end = startDate.plusDays(durationDays);
        return new TrialPeriod(startDate, end, durationDays);
    }

    public static TrialPeriod of(LocalDateTime startDate, LocalDateTime endDate) {
        if (startDate == null && endDate == null) return NO_TRIAL;
        if (startDate == null || endDate == null) {
            throw new InvalidDomainInvariantException("Both start and end dates must be provided for trial period");
        }
        int days = (int) java.time.temporal.ChronoUnit.DAYS.between(startDate, endDate);
        return new TrialPeriod(startDate, endDate, Math.max(0, days));
    }

    public boolean hasTrial() {
        return durationDays > 0 && endDate != null;
    }

    public boolean isActive(LocalDateTime at) {
        if (!hasTrial() || at == null) return false;
        return !at.isBefore(startDate) && !at.isAfter(endDate);
    }

    public boolean isExpired(LocalDateTime at) {
        if (!hasTrial() || at == null) return false;
        return at.isAfter(endDate);
    }

    public LocalDateTime getStartDate() {
        return startDate;
    }

    public LocalDateTime getEndDate() {
        return endDate;
    }

    public int getDurationDays() {
        return durationDays;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        TrialPeriod that = (TrialPeriod) o;
        return durationDays == that.durationDays &&
                Objects.equals(startDate, that.startDate) &&
                Objects.equals(endDate, that.endDate);
    }

    @Override
    public int hashCode() {
        return Objects.hash(startDate, endDate, durationDays);
    }

    @Override
    public String toString() {
        return hasTrial() ? durationDays + " days [" + startDate + " to " + endDate + "]" : "NO_TRIAL";
    }
}
