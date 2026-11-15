package com.hyrrapp.common.loadrecovery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoadRecoveryCatalogDto {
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
        private String serviceBoundary;
        private List<String> components;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InvariantDto {
        private String id;
        private String name;
        private String description;
        private String severity;
        private String enforcementRule;
    }
}

