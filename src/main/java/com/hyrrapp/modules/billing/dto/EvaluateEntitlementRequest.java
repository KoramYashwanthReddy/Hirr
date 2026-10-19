package com.hyrrapp.modules.billing.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EvaluateEntitlementRequest {

    private Long billingAccountId;
    private Long companyId;

    @NotBlank(message = "Feature code is required")
    private String featureCode;

    private Long currentUsage;
}
