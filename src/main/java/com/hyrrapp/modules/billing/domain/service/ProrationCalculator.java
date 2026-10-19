package com.hyrrapp.modules.billing.domain.service;

import com.hyrrapp.modules.billing.domain.exception.PlanChangeValidationException;
import com.hyrrapp.modules.billing.domain.model.ProrationCalculationResult;
import com.hyrrapp.modules.billing.entity.*;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Dedicated, deterministic financial calculation engine for subscription proration,
 * plan comparison, and schedule adjustments.
 *
 * Rules:
 * - All monetary arithmetic uses BigDecimal with RoundingMode.HALF_UP.
 * - Zero floating-point arithmetic.
 * - Audience compatibility strictly enforced.
 * - Currency compatibility strictly enforced.
 * - Time-based proration respects actual calendar duration without assuming a flat 30 days.
 */
@Component
public class ProrationCalculator {

    private static final long DEFAULT_PERIOD_SECONDS = 30L * 24 * 3600;

    public ProrationCalculationResult calculate(
            SubscriptionEntity subscription,
            SubscriptionPlanEntity currentPlan,
            SubscriptionPlanEntity targetPlan,
            BigDecimal targetPlanPrice,
            LocalDateTime evaluationTime,
            PlanChangeTiming requestedTiming
    ) {
        if (subscription == null) {
            throw new PlanChangeValidationException("Subscription cannot be null");
        }
        if (targetPlan == null) {
            throw new PlanChangeValidationException("Target plan cannot be null");
        }

        // 1. Audience compatibility validation
        if (subscription.getSubscriberType() != targetPlan.getAudience()) {
            throw new PlanChangeValidationException(String.format(
                    "Cross-audience plan change is not permitted. Current audience: %s, Target plan audience: %s",
                    subscription.getSubscriberType(), targetPlan.getAudience()
            ));
        }

        // 2. Currency compatibility validation
        String subscriptionCurrency = subscription.getCurrency() != null ? subscription.getCurrency() : "INR";
        String targetCurrency = targetPlan.getCurrency() != null ? targetPlan.getCurrency() : "INR";
        if (!subscriptionCurrency.equalsIgnoreCase(targetCurrency)) {
            throw new PlanChangeValidationException(String.format(
                    "Currency mismatch: Subscription is in %s but target plan is in %s",
                    subscriptionCurrency, targetCurrency
            ));
        }

        // 3. Plan status validation
        if (targetPlan.getStatus() != PlanStatus.ACTIVE) {
            throw new PlanChangeValidationException(String.format(
                    "Target plan '%s' is not active (status: %s)",
                    targetPlan.getCode(), targetPlan.getStatus()
            ));
        }

        // 4. Subscription status validation
        if (subscription.getStatus() == SubscriptionStatus.CANCELED ||
            subscription.getStatus() == SubscriptionStatus.EXPIRED ||
            subscription.getStatus() == SubscriptionStatus.INCOMPLETE) {
            throw new PlanChangeValidationException(String.format(
                    "Cannot change plan for subscription in %s status", subscription.getStatus()
            ));
        }

        // 5. Determine change type
        PlanChangeType changeType = determineChangeType(subscription, currentPlan, targetPlan, targetPlanPrice);

        // 6. Resolve timing policy
        PlanChangeTiming timing = resolveTiming(changeType, requestedTiming);

        // 7. Resolve billing period boundaries
        LocalDateTime periodStart = subscription.getCurrentPeriodStart() != null
                ? subscription.getCurrentPeriodStart()
                : (subscription.getStartDate() != null ? subscription.getStartDate() : evaluationTime);

        LocalDateTime periodEnd = subscription.getCurrentPeriodEnd() != null
                ? subscription.getCurrentPeriodEnd()
                : (subscription.getRenewalDate() != null ? subscription.getRenewalDate() : evaluationTime.plusMonths(1));

        long totalSeconds = Duration.between(periodStart, periodEnd).getSeconds();
        if (totalSeconds <= 0) {
            totalSeconds = DEFAULT_PERIOD_SECONDS;
        }

        BigDecimal currentPrice = subscription.getCurrentPrice() != null
                ? subscription.getCurrentPrice()
                : (currentPlan != null ? currentPlan.getPrice() : BigDecimal.ZERO);

        // 8. Calculate amounts based on timing
        if (timing == PlanChangeTiming.SCHEDULED_AT_RENEWAL) {
            return ProrationCalculationResult.builder()
                    .changeType(changeType)
                    .timing(timing)
                    .currentPeriodStart(periodStart)
                    .currentPeriodEnd(periodEnd)
                    .effectiveDate(periodEnd)
                    .totalPeriodSeconds(totalSeconds)
                    .remainingPeriodSeconds(0L)
                    .remainingFraction(BigDecimal.ZERO.setScale(8, RoundingMode.HALF_UP))
                    .currentPlanPrice(currentPrice.setScale(2, RoundingMode.HALF_UP))
                    .targetPlanPrice(targetPlanPrice.setScale(2, RoundingMode.HALF_UP))
                    .currency(subscriptionCurrency)
                    .proratedUnusedAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .proratedChargeAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .netAmountDue(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .creditAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .paymentRequired(false)
                    .build();
        }

        // Immediate change calculation
        long remainingSeconds;
        if (evaluationTime.isBefore(periodStart) || evaluationTime.isEqual(periodStart)) {
            remainingSeconds = totalSeconds;
        } else if (evaluationTime.isAfter(periodEnd) || evaluationTime.isEqual(periodEnd)) {
            remainingSeconds = 0L;
        } else {
            remainingSeconds = Duration.between(evaluationTime, periodEnd).getSeconds();
        }

        BigDecimal remainingFraction = BigDecimal.valueOf(remainingSeconds)
                .divide(BigDecimal.valueOf(totalSeconds), 8, RoundingMode.HALF_UP);

        BigDecimal proratedUnusedAmount = currentPrice
                .multiply(remainingFraction)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal proratedChargeAmount = targetPlanPrice
                .multiply(remainingFraction)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal netAmountDue;
        BigDecimal creditAmount;

        if (proratedChargeAmount.compareTo(proratedUnusedAmount) >= 0) {
            netAmountDue = proratedChargeAmount.subtract(proratedUnusedAmount).setScale(2, RoundingMode.HALF_UP);
            creditAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        } else {
            netAmountDue = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            creditAmount = proratedUnusedAmount.subtract(proratedChargeAmount).setScale(2, RoundingMode.HALF_UP);
        }

        boolean paymentRequired = netAmountDue.compareTo(BigDecimal.ZERO) > 0;

        return ProrationCalculationResult.builder()
                .changeType(changeType)
                .timing(timing)
                .currentPeriodStart(periodStart)
                .currentPeriodEnd(periodEnd)
                .effectiveDate(evaluationTime)
                .totalPeriodSeconds(totalSeconds)
                .remainingPeriodSeconds(remainingSeconds)
                .remainingFraction(remainingFraction)
                .currentPlanPrice(currentPrice.setScale(2, RoundingMode.HALF_UP))
                .targetPlanPrice(targetPlanPrice.setScale(2, RoundingMode.HALF_UP))
                .currency(subscriptionCurrency)
                .proratedUnusedAmount(proratedUnusedAmount)
                .proratedChargeAmount(proratedChargeAmount)
                .netAmountDue(netAmountDue)
                .creditAmount(creditAmount)
                .paymentRequired(paymentRequired)
                .build();
    }

    private PlanChangeType determineChangeType(
            SubscriptionEntity subscription,
            SubscriptionPlanEntity currentPlan,
            SubscriptionPlanEntity targetPlan,
            BigDecimal targetPlanPrice
    ) {
        if (currentPlan != null && currentPlan.getId().equals(targetPlan.getId())) {
            if (subscription.getBillingInterval() != targetPlan.getBillingInterval()) {
                return PlanChangeType.INTERVAL_CHANGE;
            }
            throw new PlanChangeValidationException("Target plan is identical to the current active plan");
        }

        // Compare explicit displayOrder if available
        if (currentPlan != null && currentPlan.getDisplayOrder() != null && targetPlan.getDisplayOrder() != null
                && !currentPlan.getDisplayOrder().equals(targetPlan.getDisplayOrder())) {
            return targetPlan.getDisplayOrder() > currentPlan.getDisplayOrder()
                    ? PlanChangeType.UPGRADE
                    : PlanChangeType.DOWNGRADE;
        }

        // Fallback to price comparison
        BigDecimal currentPrice = subscription.getCurrentPrice() != null
                ? subscription.getCurrentPrice()
                : (currentPlan != null ? currentPlan.getPrice() : BigDecimal.ZERO);

        int priceComparison = targetPlanPrice.compareTo(currentPrice);
        if (priceComparison > 0) {
            return PlanChangeType.UPGRADE;
        } else if (priceComparison < 0) {
            return PlanChangeType.DOWNGRADE;
        } else {
            return PlanChangeType.SAME_TIER_CROSSGRADE;
        }
    }

    private PlanChangeTiming resolveTiming(PlanChangeType changeType, PlanChangeTiming requestedTiming) {
        if (requestedTiming != null) {
            return requestedTiming;
        }
        return switch (changeType) {
            case UPGRADE, SAME_TIER_CROSSGRADE -> PlanChangeTiming.IMMEDIATE;
            case DOWNGRADE, INTERVAL_CHANGE -> PlanChangeTiming.SCHEDULED_AT_RENEWAL;
        };
    }
}
