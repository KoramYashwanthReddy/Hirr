package com.hyrrapp.modules.support.billing.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TriggerReconciliationRequest {
    private Long subscriptionId;
    private Long companyId;
    private Long billingCaseId;

    @NotBlank(message = "Reconciliation mode is required")
    private String reconciliationMode; // INSPECTION, ENTITLEMENT_REFRESH, CONTROLLED_CORRECTION

    private String scope; // SUBSCRIPTION, COMPANY, BILLING_CASE, GLOBAL
    private String reason;
}
