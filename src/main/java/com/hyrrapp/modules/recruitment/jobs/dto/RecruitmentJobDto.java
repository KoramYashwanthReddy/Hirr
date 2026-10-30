package com.hyrrapp.modules.recruitment.jobs.dto;

import com.hyrrapp.modules.jobs.entity.BackgroundJobEntity;
import com.hyrrapp.modules.jobs.enums.ErrorCategory;
import com.hyrrapp.modules.jobs.enums.JobStatus;
import com.hyrrapp.modules.jobs.enums.JobType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruitmentJobDto {

    private String jobId;
    private JobType jobType;
    private String jobName;
    private JobStatus status;
    private Integer priority;
    private String tenantId;
    private String aggregateType;
    private Long aggregateId;
    private String correlationId;
    private String idempotencyKey;
    private String payload;
    private LocalDateTime scheduledAt;
    private LocalDateTime nextAttemptAt;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private Integer attemptCount;
    private Integer maxAttempts;
    private String failureReason;
    private ErrorCategory errorCategory;
    private String ownerWorkerId;
    private Long executionVersion;
    private Boolean recurring;
    private String cronExpression;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static RecruitmentJobDto fromEntity(BackgroundJobEntity entity) {
        if (entity == null) {
            return null;
        }
        return RecruitmentJobDto.builder()
                .jobId(entity.getJobId())
                .jobType(entity.getJobType())
                .jobName(entity.getJobName())
                .status(entity.getStatus())
                .priority(entity.getPriority())
                .tenantId(entity.getTenantId())
                .aggregateType(entity.getAggregateType())
                .aggregateId(entity.getAggregateId())
                .correlationId(entity.getCorrelationId())
                .idempotencyKey(entity.getIdempotencyKey())
                .payload(entity.getPayload())
                .scheduledAt(entity.getScheduledAt())
                .nextAttemptAt(entity.getNextAttemptAt())
                .startedAt(entity.getStartedAt())
                .completedAt(entity.getCompletedAt())
                .attemptCount(entity.getAttemptCount())
                .maxAttempts(entity.getMaxAttempts())
                .failureReason(entity.getFailureReason())
                .errorCategory(entity.getErrorCategory())
                .ownerWorkerId(entity.getOwnerWorkerId())
                .executionVersion(entity.getExecutionVersion())
                .recurring(entity.getRecurring())
                .cronExpression(entity.getCronExpression())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

