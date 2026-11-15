package com.hyrrapp.common.observability.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateAlertRuleRequest {
    @NotBlank
    private String ruleId;
    @NotBlank
    private String ruleName;
    private String description;
    @NotBlank
    private String serviceId;
    @NotBlank
    private String metricName;
    private String operator;
    @NotNull
    private Double threshold;
    private Integer evaluationWindowSeconds;
    private Integer consecutiveFailuresRequired;
    private String severity;
    private Boolean enabled;
    private String runbookUrl;
}

