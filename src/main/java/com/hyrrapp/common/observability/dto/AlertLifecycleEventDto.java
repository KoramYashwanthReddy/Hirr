package com.hyrrapp.common.observability.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AlertLifecycleEventDto {
    private Long id;
    private String alertId;
    private String eventType;
    private String previousStatus;
    private String newStatus;
    private String actor;
    private String note;
    private Double metricValue;
    private OffsetDateTime createdAt;
}

