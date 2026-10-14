package com.hyrrapp.modules.integration.environment.dto;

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
public class EnvironmentHealthSummaryDto {

    private int totalEnvironments;
    private int activeEnvironments;
    private int totalConfigs;
    private int activeConfigs;
    private int validConfigs;
    private int warningConfigs;
    private int invalidConfigs;
    private int blockedPromotions;

    @Builder.Default
    private List<EnvironmentHealthItemDto> environmentHealth = new ArrayList<>();

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EnvironmentHealthItemDto {
        private Long environmentId;
        private String envKey;
        private String name;
        private boolean isProduction;
        private String overallStatus; // HEALTHY, DEGRADED, UNCONFIGURED, WARNING
        private int totalInstances;
        private int configuredInstances;
        private int activeInstances;
        private int validCount;
        private int errorCount;
    }
}
