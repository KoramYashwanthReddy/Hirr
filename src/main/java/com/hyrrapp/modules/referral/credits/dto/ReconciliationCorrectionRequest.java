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
public class ReconciliationCorrectionRequest {

    private String walletReference;
    private HirrCreditAccountType accountType;
    private Long ownerUserId;
    private Long companyId;

    @NotNull
    private BigDecimal creditDelta;

    @Builder.Default
    private boolean creditAccount = true;

    @NotBlank
    private String reason;

    private String reconciliationRunReference;
    private String discrepancyCategory;

    @NotBlank
    private String idempotencyKey;
}

