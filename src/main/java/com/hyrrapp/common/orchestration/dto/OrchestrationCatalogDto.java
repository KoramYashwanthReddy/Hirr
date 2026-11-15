package com.hyrrapp.common.orchestration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrchestrationCatalogDto {
    private String module;
    private String phase;
    private String title;
    private String version;
    private List<DomainDto> domains;
    private List<InvariantDto> invariants;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DomainDto {
        private String domainKey;
        private String name;
        private String description;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InvariantDto {
        private String id;
        private String name;
        private String description;
    }
}

