package com.hyrrapp.modules.billing.risk.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateRiskPolicyRequest {

    private String policyName;
    private String description;
    private String applicableOperations;

    @Min(0)
    @Max(100)
    private Integer lowThreshold;

    @Min(0)
    @Max(100)
    private Integer mediumThreshold;

    @Min(0)
    @Max(100)
    private Integer highThreshold;

    private String rulesConfigJson;
}
