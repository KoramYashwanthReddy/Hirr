package com.hyrrapp.modules.billing.catalog.dto;

import lombok.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RegistryDiagnosticsDto {
    private long totalFeatures;
    @Builder.Default
    private Map<String, Long> countByCategory = new HashMap<>();
    @Builder.Default
    private Map<String, Long> countByClassification = new HashMap<>();
    @Builder.Default
    private Map<String, Long> countByAudience = new HashMap<>();
    private long mandatoryFeatureCount;
    @Builder.Default
    private List<String> missingDependencies = new ArrayList<>();
    @Builder.Default
    private List<String> circularDependencies = new ArrayList<>();
    @Builder.Default
    private List<String> missingMetrics = new ArrayList<>();
    private boolean healthy;
}

