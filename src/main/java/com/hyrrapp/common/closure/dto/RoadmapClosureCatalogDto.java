package com.hyrrapp.common.closure.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;
import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class RoadmapClosureCatalogDto {
    private String system;
    private Integer phase;
    private Integer moduleId;
    private String moduleCode;
    private String moduleName;
    private Boolean isFinalModule;
    private Integer roadmapTotalModules;
    private Integer roadmapTotalPhases;
    private List<InvariantDefinition> invariants;
    private List<ProductionAcceptanceScorecardDto> acceptanceDomains;
    private List<ReleaseGateDto> releaseGates;

    @JsonProperty("module")
    public void unpackModule(Object moduleObj) {
        if (moduleObj instanceof Map<?, ?> map) {
            if (map.get("id") instanceof Number n) {
                this.moduleId = n.intValue();
            }
            if (map.get("code") instanceof String s) {
                this.moduleCode = s;
            }
            if (map.get("name") instanceof String s) {
                this.moduleName = s;
            }
            if (map.get("isFinalModule") instanceof Boolean b) {
                this.isFinalModule = b;
            }
            if (map.get("roadmapTotalModules") instanceof Number n) {
                this.roadmapTotalModules = n.intValue();
            }
            if (map.get("roadmapTotalPhases") instanceof Number n) {
                this.roadmapTotalPhases = n.intValue();
            }
        }
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class InvariantDefinition {
        private String code;
        private String name;
        private String description;
        private String enforcement;
    }
}
