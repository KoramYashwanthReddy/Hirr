package com.hyrrapp.modules.integration.environment.dto;

import com.hyrrapp.modules.integration.environment.model.ConfigValidationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PromotionPreviewResponse {

    private Long sourceEnvId;
    private String sourceEnvKey;
    private String sourceEnvName;

    private Long targetEnvId;
    private String targetEnvKey;
    private String targetEnvName;
    private boolean targetIsProduction;

    private Long instanceId;
    private String instanceName;
    private String providerId;

    private Long sourceConfigId;
    private Integer sourceConfigVersion;

    private boolean targetHasActiveConfig;
    private Integer targetCurrentVersion;

    private boolean promotionAllowed;
    private String eligibilityReason;

    private ConfigValidationStatus targetValidationResult;

    @Builder.Default
    private List<String> blockingErrors = new ArrayList<>();

    @Builder.Default
    private List<String> warnings = new ArrayList<>();

    @Builder.Default
    private List<ConfigPreviewDiffDto.FieldDiffDto> plannedChanges = new ArrayList<>();

    private Map<String, Object> sanitizedProposedTargetConfig;

    private String targetCredentialReferenceStrategy;
}
