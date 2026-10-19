package com.hyrrapp.modules.billing.renewal;

import com.hyrrapp.modules.billing.entity.SubscriptionEntity;

public interface RenewalPricingService {

    RenewalPricingSnapshot calculateRenewalPrice(SubscriptionEntity subscription, Long targetPlanId, Long targetPlanVersionId);
}
