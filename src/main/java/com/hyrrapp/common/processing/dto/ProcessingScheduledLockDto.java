package com.hyrrapp.common.processing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProcessingScheduledLockDto {
    private Long id;
    private String lockKey;
    private String taskName;
    private Instant lastExecutionStart;
    private Instant lastExecutionEnd;
    private String lastExecutionStatus;
    private String lockedBy;
    private Instant lockExpiresAt;
    private String logicalPeriodKey;
    private Integer missedExecutionsCount;
    private Instant updatedAt;
}

