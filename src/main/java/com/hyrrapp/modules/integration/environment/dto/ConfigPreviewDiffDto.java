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
public class ConfigPreviewDiffDto {

    private Long configId;
    private Long instanceId;
    private String instanceName;
    private Long environmentId;
    private String environmentKey;
    private Integer currentVersion;
    private Integer proposedVersion;
    private boolean hasActiveConfig;

    @Builder.Default
    private List<FieldDiffDto> differences = new ArrayList<>();

    private Map<String, Object> sanitizedActiveConfig;
    private Map<String, Object> sanitizedProposedConfig;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FieldDiffDto {
        private String key;
        private Object oldValue;
        private Object newValue;
        private String changeType; // ADDED, MODIFIED, REMOVED, UNCHANGED
    }
}
