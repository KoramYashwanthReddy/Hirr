package com.hyrrapp.modules.fraudgovernance.dto;

import com.hyrrapp.modules.fraudgovernance.model.ValidationStatus;
import com.hyrrapp.modules.fraudgovernance.model.ValidationType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RuleValidationResultDto {
    private String runReference;
    private Long ruleVersionId;
    private ValidationType validationType;
    private ValidationStatus status;
    private List<String> errors;
    private List<String> warnings;
    private String datasetScope;
    private Integer alertsGenerated;
    private String diffSummary;
    private String metricsJson;
    private LocalDateTime executedAt;
}

