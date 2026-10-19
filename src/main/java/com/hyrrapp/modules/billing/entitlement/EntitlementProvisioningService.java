package com.hyrrapp.modules.billing.entitlement;

import com.hyrrapp.modules.billing.dto.EntitlementReconciliationReportDto;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;

import java.time.LocalDateTime;
import java.util.List;

public interface EntitlementProvisioningService {

    List<SubscriptionEntitlementEntity> provisionForSubscription(SubscriptionEntity subscription, String operationRef);

    void onSubscriptionActivated(SubscriptionEntity subscription, String operationRef);

    void onSubscriptionRenewed(SubscriptionEntity subscription, LocalDateTime newPeriodEnd, String operationRef);

    void onSubscriptionUpgradedOrDowngraded(SubscriptionEntity subscription, Long newPlanId, Long newPlanVersionId, String operationRef);

    void onSubscriptionCancelled(SubscriptionEntity subscription, boolean immediate);

    void onSubscriptionExpired(SubscriptionEntity subscription);

    EntitlementReconciliationReportDto reconcileAllActiveSubscriptions();

    List<SubscriptionEntitlementEntity> reconcileSubscription(Long subscriptionId);
}
