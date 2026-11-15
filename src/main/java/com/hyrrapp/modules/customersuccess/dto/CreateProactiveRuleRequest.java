package com.hyrrapp.modules.customersuccess.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateProactiveRuleRequest {

    @NotBlank(message = "ruleKey is required")
    private String ruleKey;

    @NotBlank(message = "name is required")
    private String name;

    private String description;

    @NotBlank(message = "signalKey is required")
    private String signalKey;

    @NotBlank(message = "operator is required")
    private String operator; // GREATER_THAN, LESS_THAN, EQUALS, OVERDUE_DAYS, STALLED_DAYS

    @NotNull(message = "thresholdValue is required")
    private Double thresholdValue;

    private Integer evaluationWindowDays;

    private String applicableSegment;

    private String severity; // LOW, MEDIUM, HIGH, CRITICAL

    @NotBlank(message = "recommendationType is required")
    private String recommendationType;

    private Integer cooldownDays;

    private Boolean enabled;
}

