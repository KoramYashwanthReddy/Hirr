package com.hyrrapp.modules.anomaly.dto;

import com.hyrrapp.modules.anomaly.model.AnomalyCategory;
import com.hyrrapp.modules.anomaly.model.AnomalySeverity;
import com.hyrrapp.modules.anomaly.model.DataSufficiency;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralAnomalyFindingDto {

    private Long id;
    private String findingReference;
    private Long companyId;
    private String subjectType;
    private String subjectId;
    private String ruleCode;
    private Integer ruleVersion;
    private AnomalyCategory anomalyCategory;
    private AnomalySeverity severity;
    private String title;
    private String explanation;
    private String evidenceSummary;
    private DataSufficiency dataSufficiency;
    private Integer observationWindowSeconds;
    private String correlationId;
    private LocalDateTime detectedAt;
    private Boolean reviewed;
}

