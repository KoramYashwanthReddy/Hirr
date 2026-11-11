package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Historical record of a campaign budget allocation change (Module 80).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CampaignAllocationHistoryItemDto {
    private Long id;
    private String allocationReference;
    private Long campaignId;
    private String allocationType;
    private BigDecimal amount;
    private String currency;
    private BigDecimal previousAllocatedBudget;
    private BigDecimal newAllocatedBudget;
    private String notes;
    private Long allocatedByUserId;
    private String allocatedByUserName;
    private LocalDateTime createdAt;
}

