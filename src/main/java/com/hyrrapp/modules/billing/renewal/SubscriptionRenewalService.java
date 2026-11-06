package com.hyrrapp.modules.billing.renewal;

import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface SubscriptionRenewalService {

    RenewalExecutionSummaryDto processAllDueRenewals(String workerId);

    SubscriptionRenewalEntity processSingleRenewal(Long subscriptionId, String actorEmail);

    SubscriptionRenewalEntity processSingleRenewal(SubscriptionEntity subscription, String actorEmail);

    /** Completes a renewal whose provider authorization was later confirmed as captured. */
    boolean confirmCapturedRenewalPayment(Long paymentTransactionId, String eventId);

    SubscriptionRenewalEntity retryFailedRenewal(Long renewalId, String actorEmail);

    SubscriptionRenewalEntity manualReconcile(Long renewalId, RenewalManualReconcileRequest request, String actorEmail);

    CustomerRenewalSummaryDto getCustomerRenewalSummary(Long billingAccountId);

    List<SubscriptionRenewalEntity> getSubscriptionRenewals(Long subscriptionId);

    Page<SubscriptionRenewalEntity> filterRenewals(RenewalStatus status, Long subId, Long accountId, Pageable pageable);

    int reclaimAbandonedLeases();
}
