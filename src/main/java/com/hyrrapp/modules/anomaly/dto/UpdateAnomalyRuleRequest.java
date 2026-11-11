package com.hyrrapp.modules.anomaly.dto;

import com.hyrrapp.modules.anomaly.model.AnomalySeverity;
import jakarta.validation.constraints.Min;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateAnomalyRuleRequest {

    private String ruleName;

    private String description;

    private AnomalySeverity severity;

    private String applicableActivity;

    @Min(value = 1, message = "Window seconds must be at least 1")
    private Integer windowSeconds;

    private Double thresholdValue;

    @Min(value = 1, message = "Min observation count must be at least 1")
    private Integer minObservationCount;

    private Boolean enabled;
}

