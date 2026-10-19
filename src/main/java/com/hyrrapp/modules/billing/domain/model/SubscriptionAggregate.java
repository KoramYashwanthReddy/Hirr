package com.hyrrapp.modules.billing.domain.model;

import com.hyrrapp.modules.billing.domain.event.*;
import com.hyrrapp.modules.billing.domain.exception.InvalidDomainInvariantException;
import com.hyrrapp.modules.billing.domain.exception.SubscriptionLifecycleException;
import com.hyrrapp.modules.billing.domain.exception.TenantMismatchException;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import lombok.Builder;
import lombok.Getter;
import lombok.ToString;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Domain Aggregate Root representing a customer's subscription to a plan.
 * Encapsulates subscription lifecycle transitions, business invariants, and domain events.
 */
@Getter
@ToString
public class SubscriptionAggregate {

    private final Long id;
    private final CustomerReference customer;
    private Long planId;
    private String planCode;
    private SubscriptionStatus status;
    private BillingPeriod billingPeriod;
    private TrialPeriod trialPeriod;
    private Money currentPrice;
    private boolean autoRenew;
    private String paymentStatus;
    private LocalDateTime canceledAt;
    private String cancellationReason;
    private LocalDateTime gracePeriodEndDate;
    private int retryCount;
    private final LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    private final List<SubscriptionDomainEvent> domainEvents = new ArrayList<>();

    @Builder(toBuilder = true)
    public SubscriptionAggregate(Long id,
                                 CustomerReference customer,
                                 Long planId,
                                 String planCode,
                                 SubscriptionStatus status,
                                 BillingPeriod billingPeriod,
                                 TrialPeriod trialPeriod,
                                 Money currentPrice,
                                 Boolean autoRenew,
                                 String paymentStatus,
                                 LocalDateTime canceledAt,
                                 String cancellationReason,
                                 LocalDateTime gracePeriodEndDate,
                                 Integer retryCount,
                                 LocalDateTime createdAt,
                                 LocalDateTime updatedAt) {
        this.id = id;
        this.customer = customer;
        this.planId = planId;
        this.planCode = planCode;
        this.status = (status != null) ? status : SubscriptionStatus.ACTIVE;
        this.billingPeriod = billingPeriod;
        this.trialPeriod = trialPeriod;
        this.currentPrice = currentPrice;
        this.autoRenew = (autoRenew != null) ? autoRenew : true;
        this.paymentStatus = (paymentStatus != null) ? paymentStatus : "PAID";
        this.canceledAt = canceledAt;
        this.cancellationReason = cancellationReason;
        this.gracePeriodEndDate = gracePeriodEndDate;
        this.retryCount = (retryCount != null) ? retryCount : 0;
        this.createdAt = (createdAt != null) ? createdAt : LocalDateTime.now();
        this.updatedAt = (updatedAt != null) ? updatedAt : LocalDateTime.now();

        validateInvariants();
    }

    /**
     * Enforce fundamental domain invariants on aggregate creation and state changes.
     */
    public void validateInvariants() {
        if (customer == null) {
            throw new InvalidDomainInvariantException("Subscription aggregate must be bound to a valid CustomerReference");
        }
        if (planId == null || planId <= 0) {
            throw new InvalidDomainInvariantException("Subscription aggregate must reference a valid positive planId");
        }
        if (billingPeriod == null) {
            throw new InvalidDomainInvariantException("Subscription aggregate must have an active BillingPeriod");
        }
        if (currentPrice == null || currentPrice.isNegative()) {
            throw new InvalidDomainInvariantException("Subscription current price must be non-negative");
        }
        if (status == null) {
            throw new InvalidDomainInvariantException("Subscription status cannot be null");
        }
        if (status == SubscriptionStatus.CANCELED && canceledAt == null) {
            throw new InvalidDomainInvariantException("Canceled subscription must have a non-null canceledAt timestamp");
        }
        if (trialPeriod != null && trialPeriod.isActive(billingPeriod.getStartDate()) && status != SubscriptionStatus.TRIALING) {
            // Informational / soft invariant - allow active status if trial concluded
        }
    }

    /**
     * Verifies that the given actor/tenant owns this subscription, preventing cross-tenant access.
     */
    public void assertOwnership(Long tenantId, PlanAudience audience) {
        if (!customer.matches(tenantId, audience)) {
            throw new TenantMismatchException(String.format(
                    "Tenant access denied: Actor [id=%d, audience=%s] does not own Subscription [id=%d, customer=%s]",
                    tenantId, audience, id, customer));
        }
    }

    /**
     * Checks if the subscription is actively entitled to service.
     */
    public boolean isEntitled() {
        return status == SubscriptionStatus.ACTIVE ||
               status == SubscriptionStatus.TRIALING ||
               status == SubscriptionStatus.CANCEL_SCHEDULED ||
               status == SubscriptionStatus.IN_GRACE_PERIOD;
    }

    /**
     * Transitions subscription to ACTIVE status (e.g. following trial completion or successful payment).
     */
    public void activate(LocalDateTime activationTime) {
        if (status == SubscriptionStatus.CANCELED || status == SubscriptionStatus.EXPIRED) {
            throw new SubscriptionLifecycleException("Cannot activate a terminated subscription in status: " + status);
        }
        this.status = SubscriptionStatus.ACTIVE;
        this.paymentStatus = "PAID";
        this.retryCount = 0;
        this.gracePeriodEndDate = null;
        this.updatedAt = (activationTime != null) ? activationTime : LocalDateTime.now();

        registerEvent(new SubscriptionActivatedEvent(id, customer, planId, currentPrice));
    }

    /**
     * Cancels the subscription immediately or schedules cancellation for the end of the current period.
     */
    public void cancel(String reason, boolean immediate, LocalDateTime requestTime) {
        if (status == SubscriptionStatus.CANCELED || status == SubscriptionStatus.EXPIRED) {
            throw new SubscriptionLifecycleException("Subscription is already terminated: " + status);
        }

        LocalDateTime now = (requestTime != null) ? requestTime : LocalDateTime.now();
        this.cancellationReason = (reason != null && !reason.isBlank()) ? reason.trim() : "User requested cancellation";
        this.updatedAt = now;

        if (immediate) {
            this.status = SubscriptionStatus.CANCELED;
            this.canceledAt = now;
            this.autoRenew = false;
        } else {
            this.status = SubscriptionStatus.CANCEL_SCHEDULED;
            this.canceledAt = now;
            this.autoRenew = false;
        }

        registerEvent(new SubscriptionCanceledEvent(id, this.cancellationReason, immediate));
    }

    /**
     * Renews the subscription for the next billing cycle.
     */
    public void renew(BillingPeriod nextPeriod, Money renewalPrice) {
        if (status == SubscriptionStatus.CANCELED || status == SubscriptionStatus.EXPIRED) {
            throw new SubscriptionLifecycleException("Cannot renew a canceled or expired subscription: " + status);
        }
        if (nextPeriod == null) {
            throw new InvalidDomainInvariantException("Next billing period cannot be null for renewal");
        }
        if (!nextPeriod.getStartDate().isEqual(this.billingPeriod.getEndDate()) &&
            !nextPeriod.getStartDate().isAfter(this.billingPeriod.getStartDate())) {
            throw new InvalidDomainInvariantException("Renewal period must succeed the current billing period");
        }

        this.billingPeriod = nextPeriod;
        if (renewalPrice != null) {
            this.currentPrice = renewalPrice;
        }
        this.status = SubscriptionStatus.ACTIVE;
        this.paymentStatus = "PAID";
        this.retryCount = 0;
        this.gracePeriodEndDate = null;
        this.updatedAt = LocalDateTime.now();

        registerEvent(new SubscriptionRenewedEvent(id, nextPeriod, this.currentPrice));
    }

    /**
     * Records a payment failure and initiates grace period / retry tracking.
     */
    public void recordPaymentFailure(String failureReason, LocalDateTime gracePeriodEnd) {
        this.retryCount++;
        this.paymentStatus = "FAILED";
        this.gracePeriodEndDate = gracePeriodEnd;
        this.updatedAt = LocalDateTime.now();

        if (gracePeriodEnd != null && LocalDateTime.now().isBefore(gracePeriodEnd)) {
            this.status = SubscriptionStatus.IN_GRACE_PERIOD;
        } else {
            this.status = SubscriptionStatus.PAST_DUE;
        }
    }

    /**
     * Records payment recovery.
     */
    public void recordPaymentSuccess() {
        this.paymentStatus = "PAID";
        this.retryCount = 0;
        this.gracePeriodEndDate = null;
        if (this.status == SubscriptionStatus.PAST_DUE || this.status == SubscriptionStatus.IN_GRACE_PERIOD) {
            this.status = SubscriptionStatus.ACTIVE;
        }
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Terminates/expires the subscription when grace period elapses or scheduled cancellation date is reached.
     */
    public void expire(LocalDateTime expirationTime) {
        this.status = SubscriptionStatus.EXPIRED;
        this.autoRenew = false;
        this.updatedAt = (expirationTime != null) ? expirationTime : LocalDateTime.now();
    }

    /**
     * Switches plan and updates recurring price and period.
     */
    public void changePlan(Long newPlanId, String newPlanCode, Money newPrice, BillingPeriod newPeriod) {
        if (newPlanId == null || newPlanId <= 0) {
            throw new InvalidDomainInvariantException("New planId must be valid");
        }
        if (newPrice == null || newPrice.isNegative()) {
            throw new InvalidDomainInvariantException("New plan price cannot be negative");
        }
        this.planId = newPlanId;
        this.planCode = newPlanCode;
        this.currentPrice = newPrice;
        if (newPeriod != null) {
            this.billingPeriod = newPeriod;
        }
        this.updatedAt = LocalDateTime.now();
    }

    private void registerEvent(SubscriptionDomainEvent event) {
        this.domainEvents.add(event);
    }

    public List<SubscriptionDomainEvent> getDomainEvents() {
        return Collections.unmodifiableList(domainEvents);
    }

    public void clearDomainEvents() {
        this.domainEvents.clear();
    }
}
