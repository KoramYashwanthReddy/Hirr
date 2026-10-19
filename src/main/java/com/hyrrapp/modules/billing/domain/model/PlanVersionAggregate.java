package com.hyrrapp.modules.billing.domain.model;

import com.hyrrapp.modules.billing.domain.exception.InvalidDomainInvariantException;
import com.hyrrapp.modules.billing.domain.exception.InvalidPlanConfigurationException;
import com.hyrrapp.modules.billing.domain.exception.InvalidPlanVersionTransitionException;
import com.hyrrapp.modules.billing.domain.exception.PlanVersionImmutableException;
import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.PlanVersionStatus;
import lombok.Builder;
import lombok.Getter;
import lombok.ToString;

import java.time.LocalDateTime;

/**
 * Domain Aggregate representing an immutable revision of a subscription plan offering.
 * Guarantees strict immutability of commercial terms once published.
 */
@Getter
@ToString
public class PlanVersionAggregate {

    private final Long id;
    private final Long planId;
    private final String planCode;
    private final int versionNumber;
    private String name;
    private String description;
    private final PlanAudience audience;
    private BillingInterval billingInterval;
    private Money price;
    private int trialPeriodDays;
    private PlanLimits limits;
    private PlanVersionStatus status;
    private LocalDateTime effectiveStartDate;
    private LocalDateTime effectiveEndDate;
    private String changeSummary;
    private LocalDateTime publishedAt;
    private String publishedBy;
    private final LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private final String createdBy;
    private String updatedBy;

    @Builder(toBuilder = true)
    public PlanVersionAggregate(Long id,
                                Long planId,
                                String planCode,
                                Integer versionNumber,
                                String name,
                                String description,
                                PlanAudience audience,
                                BillingInterval billingInterval,
                                Money price,
                                Integer trialPeriodDays,
                                PlanLimits limits,
                                PlanVersionStatus status,
                                LocalDateTime effectiveStartDate,
                                LocalDateTime effectiveEndDate,
                                String changeSummary,
                                LocalDateTime publishedAt,
                                String publishedBy,
                                LocalDateTime createdAt,
                                LocalDateTime updatedAt,
                                String createdBy,
                                String updatedBy) {
        this.id = id;
        this.planId = planId;
        this.planCode = planCode;
        this.versionNumber = (versionNumber != null) ? versionNumber : 1;
        this.name = name;
        this.description = description;
        this.audience = audience;
        this.billingInterval = billingInterval;
        this.price = price;
        this.trialPeriodDays = (trialPeriodDays != null) ? trialPeriodDays : 0;
        this.limits = (limits != null) ? limits : PlanLimits.defaults();
        this.status = (status != null) ? status : PlanVersionStatus.DRAFT;
        this.effectiveStartDate = effectiveStartDate;
        this.effectiveEndDate = effectiveEndDate;
        this.changeSummary = changeSummary;
        this.publishedAt = publishedAt;
        this.publishedBy = publishedBy;
        this.createdAt = (createdAt != null) ? createdAt : LocalDateTime.now();
        this.updatedAt = (updatedAt != null) ? updatedAt : LocalDateTime.now();
        this.createdBy = createdBy;
        this.updatedBy = updatedBy;

        validateInvariants();
    }

    public void validateInvariants() {
        if (planId == null) {
            throw new InvalidDomainInvariantException("Plan ID cannot be null");
        }
        if (planCode == null || planCode.trim().isEmpty()) {
            throw new InvalidDomainInvariantException("Plan code cannot be null or empty");
        }
        if (versionNumber <= 0) {
            throw new InvalidDomainInvariantException("Version number must be strictly positive: " + versionNumber);
        }
        if (name == null || name.trim().isEmpty()) {
            throw new InvalidDomainInvariantException("Plan version name cannot be null or empty");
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

    /**
     * Publishes a draft or scheduled version, making its commercial terms immutable.
     */
    public void publish(String publisher, LocalDateTime effectiveFrom) {
        if (status != PlanVersionStatus.DRAFT && status != PlanVersionStatus.VALIDATED
                && status != PlanVersionStatus.PENDING_APPROVAL && status != PlanVersionStatus.SCHEDULED) {
            throw new InvalidPlanVersionTransitionException(status, PlanVersionStatus.PUBLISHED);
        }
        this.status = PlanVersionStatus.PUBLISHED;
        this.publishedAt = LocalDateTime.now();
        this.publishedBy = publisher;
        this.effectiveStartDate = (effectiveFrom != null) ? effectiveFrom : LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        this.updatedBy = publisher;
    }

    /**
     * Retires an active published version from sale.
     */
    public void retire(String actor) {
        if (status != PlanVersionStatus.PUBLISHED && status != PlanVersionStatus.DEPRECATED && status != PlanVersionStatus.SUPERSEDED) {
            throw new InvalidPlanVersionTransitionException(status, PlanVersionStatus.RETIRED);
        }
        this.status = PlanVersionStatus.RETIRED;
        this.effectiveEndDate = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        this.updatedBy = actor;
    }

    /**
     * Archives a draft or retired version.
     */
    public void archive(String actor) {
        if (status == PlanVersionStatus.PUBLISHED) {
            throw new InvalidPlanVersionTransitionException("Cannot archive an active PUBLISHED version directly. Retire it first.");
        }
        if (status == PlanVersionStatus.ARCHIVED) {
            return; // Idempotent
        }
        this.status = PlanVersionStatus.ARCHIVED;
        this.updatedAt = LocalDateTime.now();
        this.updatedBy = actor;
    }

    /**
     * Updates commercial terms. Strictly permitted ONLY on DRAFT versions.
     */
    public void updateCommercialTerms(Money newPrice, BillingInterval newInterval, Integer newTrialDays, PlanLimits newLimits, String actor) {
        if (status != PlanVersionStatus.DRAFT) {
            throw new PlanVersionImmutableException(id != null ? id : 0L, "commercial_terms");
        }
        if (newPrice != null) {
            if (newPrice.isNegative()) {
                throw new InvalidDomainInvariantException("Price cannot be negative");
            }
            this.price = newPrice;
        }
        if (newInterval != null) {
            this.billingInterval = newInterval;
        }
        if (newTrialDays != null) {
            if (newTrialDays < 0) {
                throw new InvalidDomainInvariantException("Trial days cannot be negative");
            }
            this.trialPeriodDays = newTrialDays;
        }
        if (newLimits != null) {
            this.limits = newLimits;
        }
        this.updatedAt = LocalDateTime.now();
        this.updatedBy = actor;
    }

    /**
     * Updates presentation metadata. Permitted on DRAFT versions.
     */
    public void updatePresentation(String newName, String newDescription, String changeSummary, String actor) {
        if (status != PlanVersionStatus.DRAFT) {
            throw new PlanVersionImmutableException(id != null ? id : 0L, "presentation");
        }
        if (newName != null && !newName.trim().isEmpty()) {
            this.name = newName.trim();
        }
        if (newDescription != null) {
            this.description = newDescription.trim();
        }
        if (changeSummary != null) {
            this.changeSummary = changeSummary.trim();
        }
        this.updatedAt = LocalDateTime.now();
        this.updatedBy = actor;
    }

    /**
     * Clones this version as a new DRAFT version with an incremented version number.
     */
    public PlanVersionAggregate cloneAsDraft(int nextVersionNumber, String changeSummary, String actor) {
        return PlanVersionAggregate.builder()
                .planId(this.planId)
                .planCode(this.planCode)
                .versionNumber(nextVersionNumber)
                .name(this.name)
                .description(this.description)
                .audience(this.audience)
                .billingInterval(this.billingInterval)
                .price(this.price)
                .trialPeriodDays(this.trialPeriodDays)
                .limits(this.limits)
                .status(PlanVersionStatus.DRAFT)
                .changeSummary(changeSummary)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .createdBy(actor)
                .updatedBy(actor)
                .build();
    }
}
