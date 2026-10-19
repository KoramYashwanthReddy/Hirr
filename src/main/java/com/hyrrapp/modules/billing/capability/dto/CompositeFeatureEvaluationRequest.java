package com.hyrrapp.modules.billing.capability.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompositeFeatureEvaluationRequest {

    @NotBlank(message = "Feature key is required")
    private String featureKey;

    private Long userId;
    private Long companyId;
    private Long billingAccountId;
    private Long currentUsage;
    private String environmentKey;
}
