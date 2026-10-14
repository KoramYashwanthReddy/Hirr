package com.hyrrapp.modules.integration.versioning.dto;

import com.hyrrapp.modules.integration.versioning.model.ChangeRiskLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChangeImpactAnalysisDto {
    private Long configId;
    private Integer configVersion;
    private Long environmentId;
    private String environmentName;
    private Long instanceId;
    private String instanceName;
    private String providerId;

    private ChangeRiskLevel overallImpactLevel;
    private int affectedWorkflowsCount;
    private int affectedWebhooksCount;
    private int affectedAlertRulesCount;
    private int affectedDownstreamTiersCount;

    @Builder.Default
    private List<DependencyImpactDto> dependencies = new ArrayList<>();

    @Builder.Default
    private List<String> mitigations = new ArrayList<>();
}
