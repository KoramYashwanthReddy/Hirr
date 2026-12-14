package com.hyrrapp.modules.featureflag.dto;

import lombok.*;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FeatureCatalogDiscoveryResponse {

    private List<DiscoveredFeatureItem> implementedFeatures;
    private List<String> categories;
    private List<String> modules;
    private List<String> owners;
    private List<String> targetingScopes;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class DiscoveredFeatureItem {
        private String flagKey;
        private String sourceKey;
        private String name;
        private String description;
        private String category;
        private String moduleName;
        private String targetingScope;
        private boolean alreadyRegistered;
        private String source;
    }
}
