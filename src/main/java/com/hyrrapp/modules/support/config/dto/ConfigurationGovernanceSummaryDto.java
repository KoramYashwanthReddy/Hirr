package com.hyrrapp.modules.support.config.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConfigurationGovernanceSummaryDto {
    private String centralizationStrategy;
    private int totalProperties;
    private int requiredProperties;
    private int optionalProperties;
    private int secretProperties;
    private int totalEnvironments;
    private boolean governanceValid;
    private Map<String, Long> propertiesByCategory;
    private Map<String, Long> propertiesByOwner;
}

