package com.hyrrapp.modules.integration.environment.dto;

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
public class EnvironmentComparisonDto {

    private Long sourceEnvId;
    private String sourceEnvKey;
    private String sourceEnvName;

    private Long targetEnvId;
    private String targetEnvKey;
    private String targetEnvName;

    @Builder.Default
    private List<InstanceComparisonItemDto> instanceComparisons = new ArrayList<>();

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InstanceComparisonItemDto {
        private Long instanceId;
        private String instanceName;
        private String providerId;

        private boolean sourceConfigured;
        private boolean targetConfigured;

        private Integer sourceVersion;
        private Integer targetVersion;

        private String sourceValidationStatus;
        private String targetValidationStatus;

        private List<ConfigPreviewDiffDto.FieldDiffDto> differences;

        private List<String> missingSettingsInTarget;
        private List<String> warnings;
    }
}
