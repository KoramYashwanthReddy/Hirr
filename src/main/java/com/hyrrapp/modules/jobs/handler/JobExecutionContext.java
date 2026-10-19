package com.hyrrapp.modules.jobs.handler;

import com.hyrrapp.modules.jobs.enums.JobType;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@Builder
public class JobExecutionContext {
    private final String jobId;
    private final JobType jobType;
    private final Integer attemptNumber;
    private final String payload;
    private final String tenantId;
    private final String correlationId;
    private final String idempotencyKey;
    private final Long aggregateId;
    private final String aggregateType;
    private final LocalDateTime scheduledAt;
}
