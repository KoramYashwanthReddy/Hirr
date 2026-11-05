package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entity.PlanChangeTiming;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConfirmPlanChangeRequest {

    @NotNull(message = "Target plan ID is required")
    private Long targetPlanId;

    private Long targetPlanVersionId;

    private PlanChangeTiming timing;

    /**
     * Provider payment ID (e.g., Razorpay payment id) required when immediate upgrade produces a positive net amount due.
     */
    private String providerPaymentId;

    private String providerOrderId;

    private String providerSignature;

    private String idempotencyKey;
}
