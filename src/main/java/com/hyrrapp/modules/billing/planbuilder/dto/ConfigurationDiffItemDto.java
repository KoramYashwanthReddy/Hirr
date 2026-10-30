package com.hyrrapp.modules.billing.planbuilder.dto;

import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConfigurationDiffItemDto {
    private String featureKey;
    private String displayName;
    private String changeType; // ENABLED, DISABLED, LIMIT_CHANGED, UNLIMITED_CHANGED, CONFIG_CHANGED, UNCHANGED
    private String oldValue;
    private String newValue;
    @Builder.Default
    private List<String> affectedDependencies = new ArrayList<>();
}

