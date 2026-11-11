package com.hyrrapp.modules.referral.recovery.dto;

import com.hyrrapp.modules.referral.recovery.enums.RecoveryExecutionStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CampaignBudgetRecoveryDto {

    private Long id;
    private String recoveryReference;
    private Long companyId;
    private Long campaignId;
    private Long budgetId;
    private String currency;

    private BigDecimal recoveredAmount;
    private BigDecimal previousAllocatedBudget;
    private BigDecimal newAllocatedBudget;
    private BigDecimal previousCompanyAvailableBalance;
    private BigDecimal newCompanyAvailableBalance;

    private RecoveryExecutionStatus recoveryStatus;
    private String idempotencyKey;
    private String reasonCode;
    private String recoveryReason;
    private Long recoveredByUserId;
    private LocalDateTime createdAt;
}

