package com.hyrrapp.modules.billing.domain.service;

import com.hyrrapp.modules.billing.domain.event.SubscriptionDomainEvent;
import com.hyrrapp.modules.billing.domain.exception.InvalidPlanConfigurationException;
import com.hyrrapp.modules.billing.domain.model.*;
import com.hyrrapp.modules.billing.entity.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * Domain Service responsible for cross-aggregate business validation, aggregate-to-entity bridging,
 * and publishing domain lifecycle events.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SubscriptionDomainService {

    private final ApplicationEventPublisher eventPublisher;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.automation.service.TransactionalOutboxService outboxService;

    public void setTransactionalOutboxService(com.hyrrapp.modules.automation.service.TransactionalOutboxService outboxService) {
        this.outboxService = outboxService;
    }

    /**
     * Converts a JPA SubscriptionEntity to a SubscriptionAggregate domain model.
     */
    public SubscriptionAggregate toAggregate(SubscriptionEntity entity, String planCode) {
        if (entity == null) {
            return null;
        }

        CustomerReference customerRef = entity.getCompanyId() != null
                ? CustomerReference.forCompany(entity.getCompanyId())
                : CustomerReference.forUser(entity.getUserId());

        LocalDateTime start = entity.getEffectiveCurrentPeriodStart();
        LocalDateTime end = entity.getEffectiveCurrentPeriodEnd() != null
                ? entity.getEffectiveCurrentPeriodEnd()
                : start.plusMonths(1);

        BillingPeriod billingPeriod = BillingPeriod.of(start, end);

        TrialPeriod trialPeriod = null;
        if (entity.getTrialExpirationDate() != null) {
            trialPeriod = TrialPeriod.of(start, entity.getTrialExpirationDate());
        }

        Money currentPrice = Money.of(entity.getCurrentPrice(), entity.getCurrency());

        return SubscriptionAggregate.builder()
                .id(entity.getId())
                .customer(customerRef)
                .planId(entity.getPlanId())
                .planCode(planCode)
                .status(entity.getStatus())
                .billingPeriod(billingPeriod)
                .trialPeriod(trialPeriod)
                .currentPrice(currentPrice)
                .autoRenew(entity.getAutoRenew())
                .paymentStatus(entity.getPaymentStatus())
                .canceledAt(entity.getCanceledAt())
                .cancellationReason(entity.getCancellationReason())
                .gracePeriodEndDate(entity.getGracePeriodEndDate())
                .retryCount(entity.getRetryCount())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    /**
     * Updates an existing SubscriptionEntity with state from the modified SubscriptionAggregate.
     */
    public void applyToEntity(SubscriptionAggregate aggregate, SubscriptionEntity entity) {
        entity.setStatus(aggregate.getStatus());
        entity.setPlanId(aggregate.getPlanId());
        entity.setCurrentPrice(aggregate.getCurrentPrice().getAmount());
        entity.setCurrency(aggregate.getCurrentPrice().getCurrency());
        entity.setStartDate(aggregate.getBillingPeriod().getStartDate());
        entity.setCurrentPeriodStart(aggregate.getBillingPeriod().getStartDate());
        entity.setRenewalDate(aggregate.getBillingPeriod().getEndDate());
        entity.setNextBillingDate(aggregate.getBillingPeriod().getEndDate());
        entity.setCurrentPeriodEnd(aggregate.getBillingPeriod().getEndDate());
        entity.setAutoRenew(aggregate.isAutoRenew());
        entity.setPaymentStatus(aggregate.getPaymentStatus());
        entity.setCanceledAt(aggregate.getCanceledAt());
        entity.setCancellationReason(aggregate.getCancellationReason());
        entity.setGracePeriodEndDate(aggregate.getGracePeriodEndDate());
        entity.setRetryCount(aggregate.getRetryCount());
    }

    /**
     * Converts a JPA SubscriptionPlanEntity to a SubscriptionPlanAggregate domain model.
     */
    public SubscriptionPlanAggregate toPlanAggregate(SubscriptionPlanEntity entity) {
        if (entity == null) {
            return null;
        }

        Money price = Money.of(entity.getPrice(), entity.getCurrency());
        PlanLimits limits = PlanLimits.fromJson(entity.getFeatureLimitsJson());

        return SubscriptionPlanAggregate.builder()
                .id(entity.getId())
                .name(entity.getName())
                .code(entity.getCode())
                .description(entity.getDescription())
                .audience(entity.getAudience())
                .billingInterval(entity.getBillingInterval())
                .price(price)
                .trialPeriodDays(entity.getTrialPeriodDays())
                .limits(limits)
                .status(entity.getStatus())
                .displayOrder(entity.getDisplayOrder())
                .effectiveDate(entity.getEffectiveDate())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    /**
     * Updates an existing SubscriptionPlanEntity with state from the modified SubscriptionPlanAggregate.
     */
    public void applyPlanToEntity(SubscriptionPlanAggregate aggregate, SubscriptionPlanEntity entity) {
        entity.setName(aggregate.getName());
        entity.setDescription(aggregate.getDescription());
        entity.setPrice(aggregate.getPrice().getAmount());
        entity.setCurrency(aggregate.getPrice().getCurrency());
        entity.setTrialPeriodDays(aggregate.getTrialPeriodDays());
        entity.setFeatureLimitsJson(aggregate.getLimits().toJson());
        entity.setStatus(aggregate.getStatus());
        entity.setDisplayOrder(aggregate.getDisplayOrder());
        entity.setEffectiveDate(aggregate.getEffectiveDate());
    }

    /**
     * Validates business compatibility when a subscription changes plans.
     */
    public void validatePlanChange(SubscriptionAggregate subscription, SubscriptionPlanAggregate newPlan) {
        if (!newPlan.isAvailableForPurchase()) {
            throw new InvalidPlanConfigurationException("Target plan is not currently active for subscription changes: " + newPlan.getCode());
        }
        if (newPlan.getAudience() != subscription.getCustomer().getAudience()) {
            throw new InvalidPlanConfigurationException(String.format(
                    "Audience mismatch: Cannot assign %s plan to customer of audience %s",
                    newPlan.getAudience(), subscription.getCustomer().getAudience()));
        }
    }

    /**
     * Publishes any uncommitted domain events recorded on an aggregate and clears them.
     */
    public void publishEvents(SubscriptionAggregate aggregate) {
        for (SubscriptionDomainEvent event : aggregate.getDomainEvents()) {
            log.info("Publishing subscription domain event: {}", event);
            eventPublisher.publishEvent(event);

            if (outboxService != null) {
                try {
                    com.hyrrapp.modules.automation.enums.EventType eventType = mapDomainEventType(event);
                    if (eventType != null) {
                        Long aggId = 0L;
                        try {
                            aggId = Long.parseLong(event.getAggregateId());
                        } catch (Exception ignored) {}

                        java.util.Map<String, Object> payload = new java.util.HashMap<>();
                        payload.put("aggregateType", event.getAggregateType());
                        payload.put("aggregateId", event.getAggregateId());
                        payload.put("occurredAt", event.getOccurredAt() != null ? event.getOccurredAt().toString() : java.time.LocalDateTime.now().toString());

                        outboxService.recordEvent(
                                eventType,
                                event.getAggregateType(),
                                aggId,
                                null,
                                "subscription_" + aggId,
                                event.getEventId(),
                                payload
                        );
                    }
                } catch (Exception ex) {
                    log.warn("Failed to record outbox event for domain event: {}", ex.getMessage());
                }
            }
        }
        aggregate.clearDomainEvents();
    }

    private com.hyrrapp.modules.automation.enums.EventType mapDomainEventType(SubscriptionDomainEvent event) {
        if (event instanceof com.hyrrapp.modules.billing.domain.event.SubscriptionActivatedEvent) {
            return com.hyrrapp.modules.automation.enums.EventType.SUBSCRIPTION_ACTIVATED;
        } else if (event instanceof com.hyrrapp.modules.billing.domain.event.SubscriptionCanceledEvent) {
            return com.hyrrapp.modules.automation.enums.EventType.SUBSCRIPTION_CANCELLED;
        } else if (event instanceof com.hyrrapp.modules.billing.domain.event.SubscriptionRenewedEvent) {
            return com.hyrrapp.modules.automation.enums.EventType.SUBSCRIPTION_RENEWED;
        }
        return null;
    }
}
