package com.hyrrapp.modules.billing.dto.superadmin;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Super Admin Background Job Monitoring DTO.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SuperAdminBackgroundJobDto {

    private Long id;
    private String jobId;
    private String jobType;
    private String jobName;
    private String status;
    private Integer priority;
    private String tenantId;
    private String aggregateType;
    private Long aggregateId;
    private Integer attemptCount;
    private Integer maxAttempts;
    private LocalDateTime scheduledAt;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private LocalDateTime nextAttemptAt;
    private String failureReason;
    private String errorCategory;
    private boolean recurring;
    private boolean paused;
    private String cronExpression;
    private boolean canRetry;
    private LocalDateTime createdAt;
}
