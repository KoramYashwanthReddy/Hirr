package com.hyrrapp.modules.support.privacy.dto;

import lombok.*;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PrivacyCatalogDto {

    private String catalogVersion;
    private String domain;
    private List<String> supportedCategories;
    private List<String> lifecycleStates;
    private List<String> retentionAnchors;
    private List<String> postRetentionActions;
    private List<String> targetResourceTypes;
    private List<String> privacyInvariants;
    private Map<String, Object> metadata;
}

