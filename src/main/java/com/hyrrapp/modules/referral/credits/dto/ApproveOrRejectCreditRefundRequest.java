package com.hyrrapp.modules.referral.credits.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApproveOrRejectCreditRefundRequest {

    @NotNull(message = "approved is required")
    private Boolean approved;

    private BigDecimal approvedCreditAmountOverride;

    @NotBlank(message = "reviewNotes is required")
    private String reviewNotes;

    @NotBlank(message = "idempotencyKey is required")
    private String idempotencyKey;
}

