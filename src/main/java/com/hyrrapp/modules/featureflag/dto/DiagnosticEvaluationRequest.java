package com.hyrrapp.modules.featureflag.dto;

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
public class DiagnosticEvaluationRequest {

    @NotBlank(message = "Feature key is required")
    private String featureKey;

    private String environmentKey;
    private Long userId;
    private Long companyId;
    private String role;
    private String requiredEntitlement;
    private Map<String, Object> attributes;
}
