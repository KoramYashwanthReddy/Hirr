package com.hyrrapp.modules.anomaly.dto;

import com.hyrrapp.modules.anomaly.model.AnomalyCategory;
import com.hyrrapp.modules.anomaly.model.AnomalySeverity;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateAnomalyRuleRequest {

    @NotBlank(message = "Rule code is required")
    private String ruleCode;

    @NotBlank(message = "Rule name is required")
    private String ruleName;

    private String description;

    @NotNull(message = "Anomaly category is required")
    private AnomalyCategory anomalyCategory;

    @Builder.Default
    private AnomalySeverity severity = AnomalySeverity.MEDIUM;

    @Builder.Default
    private String applicableActivity = "ALL";

    @NotNull(message = "Window seconds is required")
    @Min(value = 1, message = "Window seconds must be at least 1")
    @Builder.Default
    private Integer windowSeconds = 3600;

    @NotNull(message = "Threshold value is required")
    @Builder.Default
    private Double thresholdValue = 1.0;

    @NotNull(message = "Min observation count is required")
    @Min(value = 1, message = "Min observation count must be at least 1")
    @Builder.Default
    private Integer minObservationCount = 1;
}

