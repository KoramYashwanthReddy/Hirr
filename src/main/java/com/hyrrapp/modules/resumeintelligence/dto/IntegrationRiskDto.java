package com.hyrrapp.modules.resumeintelligence.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.resumeintelligence.model.RiskCategory;
import com.hyrrapp.modules.resumeintelligence.model.RiskSeverity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class IntegrationRiskDto {
    private String riskId;
    private String title;
    private String description;
    private RiskCategory category;
    private RiskSeverity severity;
    private List<Integer> affectedModules;
    private String mitigationStrategy;
    private String status;
}

