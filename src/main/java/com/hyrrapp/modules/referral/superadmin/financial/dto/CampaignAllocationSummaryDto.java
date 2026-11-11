package com.hyrrapp.modules.referral.superadmin.financial.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CampaignAllocationSummaryDto {

    private Long campaignId;
    private String campaignName;
    private Long companyId;
    private String companyName;

    private BigDecimal allocatedBudget;
    private BigDecimal reservedBudget;
    private BigDecimal consumedBudget;
    private BigDecimal availableBudget;

    private String currency;
    private String budgetStatus;
    private LocalDateTime updatedAt;
}

