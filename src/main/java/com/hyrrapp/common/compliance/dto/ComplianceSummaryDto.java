package com.hyrrapp.common.compliance.dto;

import lombok.Builder;
import lombok.Data;
import java.math.BigDecimal;

@Data
@Builder
public class ComplianceSummaryDto {
    private long totalFrameworks;
    private long applicableFrameworks;
    private long totalRequirements;
    private long totalControls;
    private long verifiedControls;
    private long failedControls;
    private long pendingVerificationControls;
    private long totalEvidenceItems;
    private long currentEvidenceItems;
    private long openGaps;
    private long activeExceptions;
    private BigDecimal overallComplianceScore; // e.g. 96.50%
    private boolean auditorZeroMutationGuard;
}

