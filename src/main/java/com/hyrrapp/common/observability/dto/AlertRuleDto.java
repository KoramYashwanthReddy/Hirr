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
public class AlertRuleDto {
    private String ruleId;
    private String ruleName;
    private String description;
    private String serviceId;
    private String metricName;
    private String operator;
    private Double threshold;
    private Integer evaluationWindowSeconds;
    private Integer consecutiveFailuresRequired;
    private String severity;
    private Boolean enabled;
    private String runbookUrl;
    private String createdBy;
    private String updatedBy;
    private OffsetDateTime updatedAt;
}

