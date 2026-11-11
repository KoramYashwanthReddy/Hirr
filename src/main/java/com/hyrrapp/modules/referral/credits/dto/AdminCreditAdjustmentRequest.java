package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminCreditAdjustmentRequest {

    @NotNull
    private HirrCreditAccountType accountType;

    private Long ownerUserId;

    private Long companyId;

    @NotNull
    private BigDecimal creditDelta;

    private boolean increaseBalance;

    @NotBlank
    private String reason;

    private String unitLabel;

    @NotBlank
    private String idempotencyKey;
}

