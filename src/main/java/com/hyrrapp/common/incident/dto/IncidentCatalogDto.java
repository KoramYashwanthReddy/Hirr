package com.hyrrapp.common.incident.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentCatalogDto {
    private String system;
    private Integer phase;
    private ModuleDefinition module;
    private GovernanceDefinition governance;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ModuleDefinition {
        private Integer id;
        private String code;
        private String name;
        private String canonicalTitle;
        private Integer phase;
        private String phaseName;
        private String status;
        private String version;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GovernanceDefinition {
        private String architecturePattern;
        private String runtime;
        private String persistence;
        private String incidentEngine;
        private List<SeverityDefinition> supportedSeverities;
        private List<String> supportedConfidenceLevels;
        private List<String> lifecycleStates;
        private List<String> breachLifecycleStates;
        private List<String> containmentActions;
        private List<String> categories;
        private List<InvariantDefinition> invariants;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SeverityDefinition {
        private String level;
        private String name;
        private String description;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InvariantDefinition {
        private String code;
        private String name;
        private String description;
        private String enforcement;
    }
}

