package com.hyrrapp.modules.billing.entitlement;

import com.hyrrapp.modules.billing.dto.SubscriptionActivationCommand;
import com.hyrrapp.modules.billing.dto.SubscriptionActivationResult;
import org.springframework.security.core.Authentication;

public interface SubscriptionActivationService {

    SubscriptionActivationResult activateSubscription(SubscriptionActivationCommand command, Authentication auth);
}
