package com.hyrrapp.modules.billing.renewal;

import com.hyrrapp.modules.billing.entity.SubscriptionEntity;

import java.time.LocalDateTime;

public interface RenewalEligibilityService {

    RenewalEligibilityResult evaluateEligibility(SubscriptionEntity subscription, LocalDateTime asOf);

    boolean isEligibleForAutomaticRenewal(SubscriptionEntity subscription, LocalDateTime asOf);
}
