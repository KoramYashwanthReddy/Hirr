package com.hyrrapp.modules.billing.renewal;

import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class RenewalEligibilityServiceImpl implements RenewalEligibilityService {

    private final SubscriptionRenewalRepository renewalRepository;

    @Override
    public RenewalEligibilityResult evaluateEligibility(SubscriptionEntity sub, LocalDateTime asOf) {
        if (sub == null) {
            return RenewalEligibilityResult.builder()
                    .eligible(false)
                    .action(RenewalEligibilityResult.EligibilityAction.INELIGIBLE)
                    .reason("Subscription is null")
                    .build();
        }

        LocalDateTime evaluationTime = (asOf != null) ? asOf : LocalDateTime.now();
        LocalDateTime dueCutoff = sub.getNextBillingDate() != null ? sub.getNextBillingDate() : sub.getRenewalDate();

        // 1. Check if due
        if (dueCutoff != null && dueCutoff.isAfter(evaluationTime)) {
            return RenewalEligibilityResult.builder()
                    .eligible(false)
                    .action(RenewalEligibilityResult.EligibilityAction.SKIP_NOT_DUE)
                    .reason("Subscription next billing date " + dueCutoff + " is after evaluation time " + evaluationTime)
                    .build();
        }

        // 2. Cancellation scheduled effective at period end
        if (sub.getStatus() == SubscriptionStatus.CANCEL_SCHEDULED) {
            return RenewalEligibilityResult.builder()
                    .eligible(false)
                    .action(RenewalEligibilityResult.EligibilityAction.EXPIRE_CANCELLED)
                    .reason("Subscription cancelled scheduled for period end; expiring without renewal")
                    .build();
        }

        // 3. Auto-renew turned off
        if (Boolean.FALSE.equals(sub.getAutoRenew())) {
            return RenewalEligibilityResult.builder()
                    .eligible(false)
                    .action(RenewalEligibilityResult.EligibilityAction.EXPIRE_NON_RENEWING)
                    .reason("Subscription auto-renew is disabled; expiring without renewal")
                    .build();
        }

        // 4. Ineligible status checks
        if (sub.getStatus() == SubscriptionStatus.CANCELED ||
            sub.getStatus() == SubscriptionStatus.EXPIRED ||
            sub.getStatus() == SubscriptionStatus.PAST_DUE) {
            return RenewalEligibilityResult.builder()
                    .eligible(false)
                    .action(RenewalEligibilityResult.EligibilityAction.INELIGIBLE)
                    .reason("Subscription is in inactive status: " + sub.getStatus())
                    .build();
        }

        // 5. Check if an unresolved renewal occurrence is currently in progress
        List<SubscriptionRenewalEntity> existingRenewals = renewalRepository.findBySubscriptionIdOrderByScheduledRenewalTimeDesc(sub.getId());
        for (SubscriptionRenewalEntity r : existingRenewals) {
            if (r.getStatus() == RenewalStatus.PROCESSING && r.isLocked(evaluationTime)) {
                return RenewalEligibilityResult.builder()
                        .eligible(false)
                        .action(RenewalEligibilityResult.EligibilityAction.SKIP_UNRESOLVED_RENEWAL)
                        .reason("Renewal occurrence " + r.getRenewalOccurrenceRef() + " is currently PROCESSING")
                        .build();
            }
            if (r.getStatus() == RenewalStatus.OUTCOME_UNKNOWN || r.getStatus() == RenewalStatus.RECONCILIATION_REQUIRED) {
                return RenewalEligibilityResult.builder()
                        .eligible(false)
                        .action(RenewalEligibilityResult.EligibilityAction.SKIP_UNRESOLVED_RENEWAL)
                        .reason("Renewal occurrence " + r.getRenewalOccurrenceRef() + " requires manual reconciliation")
                        .build();
            }
        }

        // 6. Check scheduled plan change
        Long effectivePlanId = sub.getPlanId();
        Long effectivePlanVersionId = sub.getPlanVersionId();
        boolean isScheduledChange = false;

        if (sub.getPendingPlanId() != null) {
            effectivePlanId = sub.getPendingPlanId();
            effectivePlanVersionId = sub.getPendingPlanVersionId();
            isScheduledChange = true;
            log.info("Subscription {} has scheduled plan change to planId: {}, versionId: {}",
                    sub.getId(), effectivePlanId, effectivePlanVersionId);
        }

        // Eligible for renewal
        return RenewalEligibilityResult.builder()
                .eligible(true)
                .action(RenewalEligibilityResult.EligibilityAction.RENEW)
                .effectivePlanId(effectivePlanId)
                .effectivePlanVersionId(effectivePlanVersionId)
                .scheduledPlanChange(isScheduledChange)
                .reason("Subscription is active/due and eligible for automatic renewal")
                .build();
    }

    @Override
    public boolean isEligibleForAutomaticRenewal(SubscriptionEntity subscription, LocalDateTime asOf) {
        return evaluateEligibility(subscription, asOf).isEligible();
    }
}
