package com.hyrrapp.modules.featureflag.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TargetingEvaluationContext {

    private String flagKey;
    private String environmentKey;
    private Long companyId;
    private Long userId;
    private String role;
    private String requiredEntitlement;
}
