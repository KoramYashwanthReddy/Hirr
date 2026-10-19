package com.hyrrapp.modules.billing.dunning;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminReconcileRequest {

    /**
     * Reconcile action: "MARK_PAID", "MARK_DECLINED", "RETRY_ALLOWED"
     */
    @NotBlank(message = "Reconcile action is required")
    private String action;

    private String providerPaymentId;

    @NotBlank(message = "Audit notes are required for reconciliation")
    private String notes;
}
