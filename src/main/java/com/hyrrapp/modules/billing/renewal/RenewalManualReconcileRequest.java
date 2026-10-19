package com.hyrrapp.modules.billing.renewal;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RenewalManualReconcileRequest {

    /**
     * Reconcile resolution action: ALLOW_RETRY, RESOLVE_SUCCESS, TERMINATE_FAILURE
     */
    @NotBlank(message = "Action is required")
    private String action;

    private String providerPaymentId;

    private String notes;
}
