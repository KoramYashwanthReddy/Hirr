package com.hyrrapp.common.observability.alert;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AlertRule {
    private String ruleName;
    private AlertCategory category;
    private AlertSeverity severity;
    private String metricName;
    @Builder.Default
    private String operator = ">";
    private double threshold;
    private int evaluationWindowSeconds;
    private String summary;
    private String description;
    private String runbookUrl;
}
