package com.hyrrapp.modules.billing.risk.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateRiskPolicyRequest {

    @NotBlank(message = "policyId is required")
    private String policyId;

    @NotBlank(message = "policyName is required")
    private String policyName;

    private String description;

    @Builder.Default
    private String applicableOperations = "ALL";

    @Min(0)
    @Max(100)
    @Builder.Default
    private Integer lowThreshold = 25;

    @Min(0)
    @Max(100)
    @Builder.Default
    private Integer mediumThreshold = 50;

    @Min(0)
    @Max(100)
    @Builder.Default
    private Integer highThreshold = 75;

    private String rulesConfigJson;
}
