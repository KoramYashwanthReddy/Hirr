package com.hyrrapp.common.audit.dto;

import com.hyrrapp.common.audit.entity.AuditRetentionRunEntity;
import lombok.*;

import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RetentionRunDto {
    private String runId;
    private String policyId;
    private boolean dryRun;
    private int evaluatedCount;
    private int eligibleCount;
    private int heldCount;
    private int processedCount;
    private String status;
    private String executedBy;
    private String executionSummary;
    private Instant executedAt;

    public static RetentionRunDto fromEntity(AuditRetentionRunEntity entity) {
        if (entity == null) return null;
        return RetentionRunDto.builder()
                .runId(entity.getRunId())
                .policyId(entity.getPolicyId())
                .dryRun(entity.isDryRun())
                .evaluatedCount(entity.getEvaluatedCount())
                .eligibleCount(entity.getEligibleCount())
                .heldCount(entity.getHeldCount())
                .processedCount(entity.getProcessedCount())
                .status(entity.getStatus())
                .executedBy(entity.getExecutedBy())
                .executionSummary(entity.getExecutionSummary())
                .executedAt(entity.getExecutedAt())
                .build();
    }
}

