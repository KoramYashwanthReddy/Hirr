package com.hyrrapp.modules.referral.reconciliation.dto;

import com.hyrrapp.modules.referral.reconciliation.enums.DiscrepancyInvestigationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DiscrepancyAuditLogDto {
    private Long id;
    private Long discrepancyId;
    private String action;
    private DiscrepancyInvestigationStatus previousStatus;
    private DiscrepancyInvestigationStatus newStatus;
    private Long performedByUserId;
    private String notes;
    private LocalDateTime createdAt;
}

