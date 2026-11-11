package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.CreditRedemptionWorkflowType;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreditReconciliationRunResultDto {
    private Long id;
    private String runReference;
    private String triggerMode;
    private String scopeType;
    private Long companyId;
    private Long ownerUserId;
    private Long accountPositionId;
    private CreditRedemptionWorkflowType workflowFilter;

    private boolean autoRepairEnabled;
    private Integer staleThresholdMinutes;
    private Integer batchLimit;

    private String runStatus;
    private int walletsScanned;
    private int reservationsScanned;
    private int redemptionsScanned;
    private int inconsistenciesDetected;
    private int autoRepairedCount;
    private int manualReviewCount;
    private int failedRepairsCount;

    private String idempotencyKey;
    private String correlationId;
    private String summaryNotes;
    private Long initiatedByUserId;
    private boolean idempotentReplay;

    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private List<CreditReconciliationFindingDto> findings;
}

