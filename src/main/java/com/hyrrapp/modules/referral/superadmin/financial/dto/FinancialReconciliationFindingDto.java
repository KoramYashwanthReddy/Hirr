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
public class FinancialReconciliationFindingDto {

    private Long id;
    private String findingReference;
    private Long runId;
    private String runReference;
    private String category;
    private String discrepancyType;
    private String severity;
    private String status;
    private Long companyId;
    private String companyName;
    private Long accountPositionId;
    private String description;
    private BigDecimal expectedCredits;
    private BigDecimal actualCredits;
    private BigDecimal discrepancyDelta;
    private String evidenceSummary;
    private LocalDateTime createdAt;
}

