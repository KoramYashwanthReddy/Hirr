package com.hyrrapp.common.continuity.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContinuityCatalogDto {
    private String system;
    private int phase;
    private ModuleInfo module;
    private Governance governance;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ModuleInfo {
        private int id;
        private String code;
        private String name;
        private String canonicalTitle;
        private int phase;
        private String phaseName;
        private String status;
        private String version;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Governance {
        private String architecturePattern;
        private String runtime;
        private String persistence;
        private String recoveryArchitecture;
        private List<TierClassification> tierClassification;
        private List<String> disasterScenarios;
        private List<Invariant> invariants;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TierClassification {
        private String tier;
        private String name;
        private int defaultTargetRtoMinutes;
        private int defaultTargetRpoMinutes;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Invariant {
        private String code;
        private String name;
        private String description;
        private String enforcement;
    }
}
