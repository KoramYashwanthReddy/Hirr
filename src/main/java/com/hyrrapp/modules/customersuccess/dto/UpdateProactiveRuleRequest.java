package com.hyrrapp.modules.customersuccess.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateProactiveRuleRequest {
    private String name;
    private String description;
    private Double thresholdValue;
    private Integer evaluationWindowDays;
    private String applicableSegment;
    private String severity;
    private String recommendationType;
    private Integer cooldownDays;
    private Boolean enabled;
}

