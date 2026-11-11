package com.hyrrapp.modules.referral.dispute.dto;

import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.dispute.enums.CreditAdjustmentType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateCreditAdjustmentRequest {

    private String targetWalletReference;

    @NotNull(message = "Account type is required")
    private HirrCreditAccountType targetAccountType;

    private Long targetUserId;

    private Long targetCompanyId;

    @NotNull(message = "Adjustment type is required")
    private CreditAdjustmentType adjustmentType;

    @NotNull(message = "Credit delta is required")
    @DecimalMin(value = "0.01", message = "Credit delta must be greater than zero")
    private BigDecimal creditDelta;

    private boolean increaseBalance;

    @NotBlank(message = "Adjustment reason is required")
    private String reason;

    @NotBlank(message = "Idempotency key is required")
    private String idempotencyKey;
}

