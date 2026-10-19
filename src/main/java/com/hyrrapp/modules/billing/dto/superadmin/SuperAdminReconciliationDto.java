package com.hyrrapp.modules.billing.dto.superadmin;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Super Admin reconciliation & discrepancy management DTO.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SuperAdminReconciliationDto {

    private Long id;
    private Long billingAccountId;
    private String billingAccountName;
    private String metricKey;
    private String discrepancyType;
    private BigDecimal expectedCount;
    private BigDecimal actualCount;
    private BigDecimal discrepancyDifference;
    private LocalDateTime detectedAt;
    private String status;
    private String resolutionNotes;
    private String actionTaken;
    private LocalDateTime resolvedAt;
    private String resolvedBy;
    private LocalDateTime createdAt;
}
