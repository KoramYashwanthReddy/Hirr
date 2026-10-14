package com.hyrrapp.modules.featureflag.dto;

import lombok.*;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyEffectiveFeatureResponse {

    private Long companyId;
    private String companyName;
    private String featureKey;
    private String environmentKey;
    private boolean eligible;
    private EvaluationReasonCode reasonCode;
    private String reason;
    private CompanyOverrideResponse activeOverride;
    private Instant evaluatedAt;
}
