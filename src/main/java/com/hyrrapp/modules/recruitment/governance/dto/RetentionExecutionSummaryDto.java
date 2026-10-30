package com.hyrrapp.modules.recruitment.governance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RetentionExecutionSummaryDto {
    private LocalDateTime executedAt;
    private long totalEvaluated;
    private long totalAnonymized;
    private long totalArchived;
    private long totalHardDeleted;
    private long totalProtectedByLegalHold;
    private Map<String, Long> policyBreakdown;
    private String status;
}

