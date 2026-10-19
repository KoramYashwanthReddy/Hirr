package com.hyrrapp.modules.billing.reconciliation;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Duration;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReconciliationRunResponseDto {
    private Long id;
    private String runRef;
    private ReconciliationRunType runType;
    private ReconciliationScope scope;
    private Long scopeTargetId;
    private boolean dryRun;
    private ReconciliationRunStatus status;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Long durationMs;
    private int itemsScanned;
    private int discrepanciesDetected;
    private int discrepanciesRepaired;
    private int discrepanciesUnresolved;
    private int discrepanciesRequiringReview;
    private String categoryCountsJson;
    private String severityCountsJson;
    private String checkpointJson;
    private int rulesExecutedCount;
    private int failedChecksCount;
    private boolean providerAvailable;
    private String summary;
    private String triggeredBy;
    private LocalDateTime createdAt;

    public static ReconciliationRunResponseDto fromEntity(ReconciliationRunEntity entity) {
        if (entity == null) return null;
        Long duration = null;
        if (entity.getStartTime() != null && entity.getEndTime() != null) {
            duration = Duration.between(entity.getStartTime(), entity.getEndTime()).toMillis();
        }

        return ReconciliationRunResponseDto.builder()
                .id(entity.getId())
                .runRef(entity.getRunRef())
                .runType(entity.getRunType())
                .scope(entity.getScope())
                .scopeTargetId(entity.getScopeTargetId())
                .dryRun(entity.isDryRun())
                .status(entity.getStatus())
                .startTime(entity.getStartTime())
                .endTime(entity.getEndTime())
                .durationMs(duration)
                .itemsScanned(entity.getItemsScanned())
                .discrepanciesDetected(entity.getDiscrepanciesDetected())
                .discrepanciesRepaired(entity.getDiscrepanciesRepaired())
                .discrepanciesUnresolved(entity.getDiscrepanciesUnresolved())
                .discrepanciesRequiringReview(entity.getDiscrepanciesRequiringReview())
                .categoryCountsJson(entity.getCategoryCountsJson())
                .severityCountsJson(entity.getSeverityCountsJson())
                .checkpointJson(entity.getCheckpointJson())
                .rulesExecutedCount(entity.getRulesExecutedCount())
                .failedChecksCount(entity.getFailedChecksCount())
                .providerAvailable(entity.isProviderAvailable())
                .summary(entity.getSummary())
                .triggeredBy(entity.getTriggeredBy())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
