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
public class AlertOccurrenceDto {
    private String alertId;
    private String ruleId;
    private String fingerprint;
    private String serviceId;
    private String metricName;
    private String severity;
    private String status;
    private Double currentValue;
    private Double thresholdValue;
    private String summary;
    private Integer occurrenceCount;
    private OffsetDateTime firstTriggeredAt;
    private OffsetDateTime lastTriggeredAt;
    private OffsetDateTime acknowledgedAt;
    private String acknowledgedBy;
    private String acknowledgementNote;
    private OffsetDateTime resolvedAt;
    private String resolvedBy;
    private String resolutionReason;
}

