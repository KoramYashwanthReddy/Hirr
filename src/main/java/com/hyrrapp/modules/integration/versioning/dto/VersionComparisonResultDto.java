package com.hyrrapp.modules.integration.versioning.dto;

import com.hyrrapp.modules.integration.versioning.model.ChangeClassification;
import com.hyrrapp.modules.integration.versioning.model.ChangeRiskLevel;
import com.hyrrapp.modules.integration.versioning.model.CompatibilityAssessmentStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VersionComparisonResultDto {
    private Long sourceConfigId;
    private Integer sourceVersion;
    private String sourceEnvironmentKey;

    private Long targetConfigId;
    private Integer targetVersion;
    private String targetEnvironmentKey;

    private Long instanceId;
    private String instanceName;

    private ChangeClassification overallClassification;
    private ChangeRiskLevel overallRiskLevel;

    @Builder.Default
    private List<String> riskReasons = new ArrayList<>();

    private CompatibilityAssessmentStatus compatibilityStatus;

    @Builder.Default
    private List<FieldDifferenceDto> differences = new ArrayList<>();

    private boolean requiresApproval;

    @Builder.Default
    private Map<String, Object> sanitizedSourceData = new HashMap<>();

    @Builder.Default
    private Map<String, Object> sanitizedTargetData = new HashMap<>();
}
