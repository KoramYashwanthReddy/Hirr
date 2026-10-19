package com.hyrrapp.modules.billing.domain.model;

import com.hyrrapp.modules.billing.domain.exception.InvalidDomainInvariantException;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * Immutable value object representing a complete subscription schedule snapshot.
 */
@Getter
@EqualsAndHashCode
@ToString
public final class SubscriptionSchedule implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int anchorDay;
    private final BillingScheduleConfiguration configuration;
    private final LocalDateTime currentPeriodStart;
    private final LocalDateTime currentPeriodEnd;
    private final LocalDateTime nextRenewalDate;
    private final LocalDateTime trialExpirationDate;
    private final LocalDateTime canceledAt;
    private final boolean autoRenew;
    private final ZoneId timezone;

    @Builder
    public SubscriptionSchedule(int anchorDay,
                                BillingScheduleConfiguration configuration,
                                LocalDateTime currentPeriodStart,
                                LocalDateTime currentPeriodEnd,
                                LocalDateTime nextRenewalDate,
                                LocalDateTime trialExpirationDate,
                                LocalDateTime canceledAt,
                                Boolean autoRenew,
                                ZoneId timezone) {
        if (configuration == null) {
            throw new InvalidDomainInvariantException("Schedule configuration cannot be null");
        }
        if (currentPeriodStart == null) {
            throw new InvalidDomainInvariantException("Current period start cannot be null");
        }
        if (currentPeriodEnd == null) {
            throw new InvalidDomainInvariantException("Current period end cannot be null");
        }
        if (currentPeriodEnd.isBefore(currentPeriodStart)) {
            throw new InvalidDomainInvariantException("Current period end (" + currentPeriodEnd + ") cannot be before start (" + currentPeriodStart + ")");
        }

        this.anchorDay = (anchorDay >= 1 && anchorDay <= 31) ? anchorDay : currentPeriodStart.getDayOfMonth();
        this.configuration = configuration;
        this.currentPeriodStart = currentPeriodStart;
        this.currentPeriodEnd = currentPeriodEnd;
        this.nextRenewalDate = nextRenewalDate != null ? nextRenewalDate : currentPeriodEnd;
        this.trialExpirationDate = trialExpirationDate;
        this.canceledAt = canceledAt;
        this.autoRenew = autoRenew != null ? autoRenew : true;
        this.timezone = timezone != null ? timezone : ZoneOffset.UTC;
    }

    public boolean isTrialActive(LocalDateTime asOf) {
        if (trialExpirationDate == null || asOf == null) {
            return false;
        }
        return asOf.isBefore(trialExpirationDate);
    }

    public boolean isRenewalDue(LocalDateTime asOf) {
        if (nextRenewalDate == null || asOf == null) {
            return false;
        }
        return !nextRenewalDate.isAfter(asOf);
    }
}
