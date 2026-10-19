package com.hyrrapp.modules.billing.checkout;

import com.hyrrapp.modules.billing.entity.BillingInterval;
import jakarta.validation.constraints.NotNull;
import lombok.*;

/**
 * Request payload for authoritative server-side checkout preview without persisting state.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CheckoutPreviewRequest {

    @NotNull(message = "Plan ID is required for checkout preview")
    private Long planId;

    private Long planVersionId;

    private BillingInterval billingInterval;

    private Long billingAccountId;

    @Builder.Default
    private Integer seatQuantity = 1;

    private String couponCode;

    private String currency;
}
