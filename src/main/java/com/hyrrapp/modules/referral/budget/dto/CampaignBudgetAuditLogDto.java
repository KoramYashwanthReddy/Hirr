package com.hyrrapp.modules.referral.budget.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CampaignBudgetAuditLogDto {

    private String auditUuid;
    private Long budgetId;
    private Long companyId;
    private Long campaignId;
    private Long reservationId;
    private String actionType;
    private BigDecimal previousAllocated;
    private BigDecimal newAllocated;
    private BigDecimal previousReserved;
    private BigDecimal newReserved;
    private BigDecimal previousConsumed;
    private BigDecimal newConsumed;
    private BigDecimal previousAvailable;
    private BigDecimal newAvailable;
    private BigDecimal deltaAmount;
    private String currency;
    private Long actorId;
    private String reason;
    private LocalDateTime createdAt;
}

