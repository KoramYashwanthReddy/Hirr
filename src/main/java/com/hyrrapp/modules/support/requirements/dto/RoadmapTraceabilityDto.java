package com.hyrrapp.modules.support.requirements.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoadmapTraceabilityDto {

    private int totalPhases;
    private int totalModules;
    private List<RoadmapPhaseDto> phases;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RoadmapPhaseDto {
        private int phaseNumber;
        private String phaseName;
        private List<RoadmapModuleDto> modules;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RoadmapModuleDto {
        private int moduleNumber;
        private String canonicalName;
        private String domain;
        private List<String> mappedRequirementIds;
        private String implementationStatus; // SPECIFIED, IMPLEMENTED, PENDING
    }
}

