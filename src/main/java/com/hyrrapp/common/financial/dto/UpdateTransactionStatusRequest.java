package com.hyrrapp.common.financial.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateTransactionStatusRequest {

    @NotBlank(message = "status is required")
    private String status;

    private String providerPaymentId;

    private String failureReason;

    private Boolean entitlementApplied;

    private String notes;
}

