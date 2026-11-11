package com.hyrrapp.modules.referral.budget.dto;

import com.hyrrapp.modules.referral.budget.enums.BudgetAllocationType;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CampaignBudgetAllocationDto {

    private Long id;
    private String allocationReference;
    private Long budgetId;
    private Long companyId;
    private Long campaignId;
    private BudgetAllocationType allocationType;
    private BigDecimal amount;
    private String currency;
    private BigDecimal previousAllocatedBudget;
    private BigDecimal newAllocatedBudget;
    private String idempotencyKey;
    private String notes;
    private Long allocatedByUserId;
    private LocalDateTime createdAt;
}

