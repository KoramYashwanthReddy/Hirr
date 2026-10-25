package com.hyrrapp.common.observability.alert;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AlertEvent {
    private String alertId;
    private String ruleName;
    private AlertCategory category;
    private AlertSeverity severity;
    private double currentMetricValue;
    private double threshold;
    @Builder.Default
    private String status = "FIRING"; // FIRING, RESOLVED, ACKNOWLEDGED
    private Instant triggeredAt;
    private Instant resolvedAt;
    @Builder.Default
    private Map<String, String> labels = new HashMap<>();
    @Builder.Default
    private Map<String, String> annotations = new HashMap<>();
}
