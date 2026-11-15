package com.hyrrapp.modules.customersuccess.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProactiveRuleDto {
    private String ruleId;
    private String ruleKey;
    private String name;
    private String description;
    private String signalKey;
    private String operator;
    private Double thresholdValue;
    private Integer evaluationWindowDays;
    private String applicableSegment;
    private String severity;
    private String recommendationType;
    private Integer cooldownDays;
    private Boolean enabled;
    private Integer ruleVersion;
    private Long createdById;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

