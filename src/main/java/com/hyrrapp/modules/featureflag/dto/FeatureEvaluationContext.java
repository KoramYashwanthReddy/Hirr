package com.hyrrapp.modules.featureflag.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeatureEvaluationContext {

    private String featureKey;
    private String environmentKey; // Optional: Server-side resolver takes precedence unless admin simulation
    private Long userId;
    private Long companyId;
    private String role;
    private String requiredEntitlement;
    private Map<String, Object> attributes;
}
