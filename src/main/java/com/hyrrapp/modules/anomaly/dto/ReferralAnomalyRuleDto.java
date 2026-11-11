package com.hyrrapp.modules.anomaly.dto;

import com.hyrrapp.modules.anomaly.model.AnomalyCategory;
import com.hyrrapp.modules.anomaly.model.AnomalySeverity;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralAnomalyRuleDto {

    private Long id;
    private String ruleCode;
    private String ruleName;
    private String description;
    private AnomalyCategory anomalyCategory;
    private AnomalySeverity severity;
    private String applicableActivity;
    private Integer windowSeconds;
    private Double thresholdValue;
    private Integer minObservationCount;
    private Integer ruleVersion;
    private Boolean enabled;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

