package com.hyrrapp.modules.support.monitoring.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MonitoringQueryFilter {
    private String source; // WORKFLOW_AUTOMATION, BACKGROUND_JOB, NOTIFICATION_DELIVERY, WEBHOOK_DELIVERY
    private String status; // Normalized or canonical status
    private String failureCategory;
    private String correlationId;
    private Long tenantId;
    private Instant fromTime;
    private Instant toTime;
    private Integer page;
    private Integer size;
}

