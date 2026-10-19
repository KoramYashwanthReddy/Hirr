package com.hyrrapp.modules.billing.service;

import com.hyrrapp.modules.billing.dto.ConfirmPlanChangeRequest;
import com.hyrrapp.modules.billing.dto.PlanChangePreviewDto;
import com.hyrrapp.modules.billing.dto.PlanChangePreviewRequest;
import com.hyrrapp.modules.billing.dto.PlanChangeResultDto;
import org.springframework.security.core.Authentication;

import java.util.List;

public interface SubscriptionPlanChangeService {

    /**
     * Computes a side-effect-free, read-only plan change and proration preview.
     */
    PlanChangePreviewDto previewPlanChange(Long subscriptionId, PlanChangePreviewRequest request, Authentication auth);

    /**
     * Confirms and executes an upgrade, downgrade, or schedule change.
     */
    PlanChangeResultDto confirmPlanChange(Long subscriptionId, ConfirmPlanChangeRequest request, Authentication auth);

    /**
     * Retrieves the active pending scheduled plan change for a subscription, if one exists.
     */
    PlanChangeResultDto getPendingPlanChange(Long subscriptionId, Authentication auth);

    /**
     * Cancels a pending scheduled plan change before it takes effect at renewal.
     */
    PlanChangeResultDto cancelPendingPlanChange(Long subscriptionId, Authentication auth);

    /**
     * Lists the full audit history of plan changes for the subscription.
     */
    List<PlanChangeResultDto> listPlanChangeHistory(Long subscriptionId, Authentication auth);

    /**
     * Executes a scheduled plan change when the renewal boundary is reached.
     */
    PlanChangeResultDto applyScheduledPlanChange(Long subscriptionId);

    /**
     * Administrative plan change with complete financial audit, proration calculation, and lifecycle record.
     */
    PlanChangeResultDto adminChangePlan(Long subscriptionId, Long newPlanId, boolean immediate, String providerPaymentId, String actorEmail);
}
