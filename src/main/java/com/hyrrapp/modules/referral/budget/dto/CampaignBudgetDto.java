package com.hyrrapp.modules.referral.budget.dto;

import com.hyrrapp.modules.referral.budget.enums.CampaignBudgetStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CampaignBudgetDto {

    private Long id;
    private String budgetCode;
    private Long companyId;
    private Long campaignId;
    private String currency;
    private BigDecimal allocatedBudget;
    private BigDecimal reservedAmount;
    private BigDecimal consumedAmount;
    private BigDecimal availableBudget;
    private CampaignBudgetStatus status;
    private boolean isExhausted;
    private LocalDateTime exhaustedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

