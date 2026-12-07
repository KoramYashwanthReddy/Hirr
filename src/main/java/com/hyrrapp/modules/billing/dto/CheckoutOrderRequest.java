package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CheckoutOrderRequest {

    @NotNull(message = "planId is required")
    private Long planId;

    private BillingInterval billingInterval;

    private String couponCode;

    private PaymentProviderType provider;

    private String idempotencyKey;

    private Long billingAccountId;

    private Long companyId;
}
