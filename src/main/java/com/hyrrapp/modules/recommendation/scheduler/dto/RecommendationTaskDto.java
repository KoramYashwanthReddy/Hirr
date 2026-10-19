package com.hyrrapp.modules.recommendation.scheduler.dto;

import com.hyrrapp.modules.recommendation.scheduler.entity.RecommendationBackgroundTask;
import com.hyrrapp.modules.recommendation.scheduler.enums.RecommendationTaskFailureCategory;
import com.hyrrapp.modules.recommendation.scheduler.enums.RecommendationTaskStatus;
import com.hyrrapp.modules.recommendation.scheduler.enums.RecommendationTaskType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Safe, sanitized view of a recommendation background task for operational APIs.
 * Excludes sensitive payloads, credentials, and raw stack traces.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecommendationTaskDto {

    private String taskId;
    private RecommendationTaskType taskType;
    private RecommendationTaskStatus status;
    private int priority;
    private Long userId;
    private Long companyId;
    private Long jobId;
    private String referenceId;
    private int attempts;
    private int maxAttempts;
    private LocalDateTime scheduledAt;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private LocalDateTime leaseExpiresAt;
    private String claimedBy;
    private RecommendationTaskFailureCategory failureCategory;
    private String failureMessage;
    private String correlationId;
    private Long sourceDataVersion;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static RecommendationTaskDto fromEntity(RecommendationBackgroundTask entity) {
        if (entity == null) {
            return null;
        }
        return RecommendationTaskDto.builder()
                .taskId(entity.getTaskId())
                .taskType(entity.getTaskType())
                .status(entity.getStatus())
                .priority(entity.getPriority())
                .userId(entity.getUserId())
                .companyId(entity.getCompanyId())
                .jobId(entity.getJobId())
                .referenceId(entity.getReferenceId())
                .attempts(entity.getAttempts())
                .maxAttempts(entity.getMaxAttempts())
                .scheduledAt(entity.getScheduledAt())
                .startedAt(entity.getStartedAt())
                .completedAt(entity.getCompletedAt())
                .leaseExpiresAt(entity.getLeaseExpiresAt())
                .claimedBy(entity.getClaimedBy())
                .failureCategory(entity.getFailureCategory())
                .failureMessage(entity.getFailureMessage())
                .correlationId(entity.getCorrelationId())
                .sourceDataVersion(entity.getSourceDataVersion())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
