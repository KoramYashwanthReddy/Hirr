package com.hyrrapp.modules.referral.ledger.period.dto;

import com.hyrrapp.modules.referral.ledger.period.enums.FinancialPeriodStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FinancialPeriodAuditLogDto {

    private Long id;
    private Long financialPeriodId;
    private String action;
    private FinancialPeriodStatus previousStatus;
    private FinancialPeriodStatus newStatus;
    private Long performedByUserId;
    private String notes;
    private LocalDateTime createdAt;
}

