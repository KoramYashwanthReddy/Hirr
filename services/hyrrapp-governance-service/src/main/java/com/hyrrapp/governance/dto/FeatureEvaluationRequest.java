package com.hyrrapp.governance.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeatureEvaluationRequest {
    @NotBlank
    private String flagKey;
    private String userId;
    private String tenantId;
    private String role;
    private String environment;
    private Map<String, Object> customAttributes;
}
