package com.hyrrapp.modules.billing.domain.model;

import com.hyrrapp.modules.billing.domain.exception.InvalidDomainInvariantException;
import com.hyrrapp.modules.billing.domain.exception.InvalidPlanConfigurationException;
import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.PlanStatus;
import lombok.Builder;
import lombok.Getter;
import lombok.ToString;

import java.time.LocalDateTime;

/**
 * Domain Aggregate Root representing a catalog subscription plan offering.
 * Encapsulates pricing, entitlement limits, audience scoping, and lifecycle state.
 */
@Getter
@ToString
public class SubscriptionPlanAggregate {

    private final Long id;
    private String name;
    private final String code;
    private String description;
    private final PlanAudience audience;
    private final BillingInterval billingInterval;
    private Money price;
    private int trialPeriodDays;
    private PlanLimits limits;
    private PlanStatus status;
    private int displayOrder;
    private LocalDateTime effectiveDate;
    private final LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @Builder(toBuilder = true)
    public SubscriptionPlanAggregate(Long id,
                                     String name,
                                     String code,
                                     String description,
                                     PlanAudience audience,
                                     BillingInterval billingInterval,
                                     Money price,
                                     Integer trialPeriodDays,
                                     PlanLimits limits,
                                     PlanStatus status,
                                     Integer displayOrder,
                                     LocalDateTime effectiveDate,
                                     LocalDateTime createdAt,
                                     LocalDateTime updatedAt) {
        this.id = id;
        this.name = name;
        this.code = code;
        this.description = description;
        this.audience = audience;
        this.billingInterval = billingInterval;
        this.price = price;
        this.trialPeriodDays = (trialPeriodDays != null) ? trialPeriodDays : 0;
        this.limits = (limits != null) ? limits : PlanLimits.defaults();
        this.status = (status != null) ? status : PlanStatus.ACTIVE;
        this.displayOrder = (displayOrder != null) ? displayOrder : 1;
        this.effectiveDate = effectiveDate;
        this.createdAt = (createdAt != null) ? createdAt : LocalDateTime.now();
        this.updatedAt = (updatedAt != null) ? updatedAt : LocalDateTime.now();

        validateInvariants();
    }

    /**
     * Enforce core plan domain invariants.
     */
    public void validateInvariants() {
        if (code == null || code.trim().isEmpty()) {
            throw new InvalidDomainInvariantException("Plan code cannot be null or empty");
        }
        if (!code.matches("^[A-Za-z0-9_-]+$")) {
            throw new InvalidPlanConfigurationException("Plan code must be alphanumeric with optional dashes and underscores: " + code);
        }
        if (name == null || name.trim().isEmpty()) {
            throw new InvalidDomainInvariantException("Plan name cannot be null or empty");
        }
        if (audience == null) {
            throw new InvalidDomainInvariantException("Plan audience cannot be null");
        }
        if (billingInterval == null) {
            throw new InvalidDomainInvariantException("Billing interval cannot be null");
        }
        if (price == null || price.isNegative()) {
            throw new InvalidDomainInvariantException("Plan price must be non-negative");
        }
        if (trialPeriodDays < 0) {
            throw new InvalidDomainInvariantException("Trial period days cannot be negative: " + trialPeriodDays);
        }
    }

    public boolean isAvailableForPurchase() {
        return status == PlanStatus.ACTIVE;
    }

    public void activate() {
        if (status == PlanStatus.ARCHIVED) {
            throw new InvalidPlanConfigurationException("Cannot activate an archived plan");
        }
        this.status = PlanStatus.ACTIVE;
        this.updatedAt = LocalDateTime.now();
    }

    public void deactivate() {
        if (status == PlanStatus.ARCHIVED) {
            throw new InvalidPlanConfigurationException("Cannot deactivate an archived plan");
        }
        this.status = PlanStatus.INACTIVE;
        this.updatedAt = LocalDateTime.now();
    }

    public void archive() {
        this.status = PlanStatus.ARCHIVED;
        this.updatedAt = LocalDateTime.now();
    }

    public void updatePresentation(String newName, String newDescription, Integer newDisplayOrder) {
        if (newName != null && !newName.trim().isEmpty()) {
            this.name = newName.trim();
        }
        if (newDescription != null) {
            this.description = newDescription.trim();
        }
        if (newDisplayOrder != null) {
            this.displayOrder = newDisplayOrder;
        }
        this.updatedAt = LocalDateTime.now();
    }

    public void updatePricing(Money newPrice) {
        if (newPrice == null || newPrice.isNegative()) {
            throw new InvalidDomainInvariantException("Updated plan price must be non-negative");
        }
        this.price = newPrice;
        this.updatedAt = LocalDateTime.now();
    }

    public void updateLimits(PlanLimits newLimits) {
        if (newLimits == null) {
            throw new InvalidDomainInvariantException("Plan limits cannot be null");
        }
        this.limits = newLimits;
        this.updatedAt = LocalDateTime.now();
    }
}
