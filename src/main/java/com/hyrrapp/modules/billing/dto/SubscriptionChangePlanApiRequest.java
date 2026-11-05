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
public class SubscriptionChangePlanApiRequest {

    private Long subscriptionId;

    private Long companyId;

    @NotNull(message = "targetPlanId is required")
    private Long targetPlanId;

    private Long targetPlanVersionId;

    private PlanChangeTiming timing;

    private String providerPaymentId;

    private String providerOrderId;

    private String providerSignature;

    private String idempotencyKey;
}
