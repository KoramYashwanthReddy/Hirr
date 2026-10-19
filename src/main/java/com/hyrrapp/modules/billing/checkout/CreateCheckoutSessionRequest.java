package com.hyrrapp.modules.billing.checkout;

import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateCheckoutSessionRequest {

    @NotNull(message = "Plan ID is required")
    private Long planId;

    private Long planVersionId;

    private BillingInterval billingInterval;

    private Long billingAccountId;

    private CheckoutOperationType operationType;

    /** If PLAN_CHANGE, RENEWAL, or TRIAL_CONVERSION, the existing subscription ID */
    private Long subscriptionId;

    private String couponCode;

    private PaymentProviderType provider;

    private String idempotencyKey;

    private Integer seatQuantity;

    private String notes;
}
