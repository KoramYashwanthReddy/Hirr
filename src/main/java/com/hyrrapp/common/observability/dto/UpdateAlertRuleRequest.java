package com.hyrrapp.common.observability.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateAlertRuleRequest {
    private String ruleName;
    private String description;
    private String operator;
    private Double threshold;
    private Integer evaluationWindowSeconds;
    private Integer consecutiveFailuresRequired;
    private String severity;
    private Boolean enabled;
    private String runbookUrl;
}

