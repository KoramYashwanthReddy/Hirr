package com.hyrrapp.modules.billing.service;

import com.hyrrapp.modules.billing.domain.model.BillingIntervalUnit;
import com.hyrrapp.modules.billing.dto.SchedulePreviewDto;
import com.hyrrapp.modules.billing.dto.SubscriptionScheduleDto;
import com.hyrrapp.modules.billing.dto.UpdateScheduleRequest;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;

public interface SubscriptionScheduleService {

    /**
     * Retrieves the authoritative billing schedule for a subscription with server-side tenant verification.
     */
    SubscriptionScheduleDto getSubscriptionSchedule(Long subscriptionId);

    /**
     * Previews the next period boundaries for a proposed interval change without mutating state.
     */
    SchedulePreviewDto previewScheduleChange(Long subscriptionId, BillingIntervalUnit newUnit, int newCount);

    /**
     * Initializes a subscription schedule on activation or creation.
     */
    SubscriptionScheduleDto initializeSchedule(SubscriptionEntity subscription, BillingIntervalUnit unit, int count, LocalDateTime anchor);

    /**
     * Explicitly updates a subscription's schedule configuration.
     */
    SubscriptionScheduleDto updateSubscriptionSchedule(Long subscriptionId, UpdateScheduleRequest request, String actorEmail);

    /**
     * Advances the billing schedule ONLY upon verified, confirmed successful payment renewal.
     */
    SubscriptionEntity advanceScheduleOnConfirmedRenewal(Long subscriptionId, String transactionNo, LocalDateTime confirmedAt);

    /**
     * Handles a failed renewal payment attempt without falsely advancing the billing schedule.
     */
    SubscriptionEntity handleFailedPayment(Long subscriptionId, String reason);

    /**
     * Identifies subscriptions whose renewal boundary is due as of the cutoff point (Internal / Administrative).
     */
    Page<SubscriptionScheduleDto> findDueRenewals(LocalDateTime cutoffUtc, Pageable pageable);
}
