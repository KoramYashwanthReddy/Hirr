package com.hyrrapp.modules.support.job.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobDeadLetterDto {
    private String deadLetterId;
    private String jobId;
    private String jobType;
    private Long tenantId;
    private String reason;
    private String finalErrorCategory;
    private String safeErrorSummary;
    private Integer attemptCount;
    private Instant quarantinedAt;
    private Instant requeuedAt;
    private String requeuedBy;
    private String requeueReason;
}

