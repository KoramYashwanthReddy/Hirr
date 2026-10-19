package com.hyrrapp.modules.billing.capability.dto;

import com.hyrrapp.modules.billing.capability.PlanCapabilityStatus;
import com.hyrrapp.modules.billing.entitlement.EntitlementValueType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpsertPlanCapabilityRequest {

    @NotBlank(message = "Feature code is required")
    private String featureCode;

    private String featureName;

    @NotNull(message = "Value type is required")
    private EntitlementValueType valueType;

    private Boolean booleanValue;
    private Long numericLimit;

    @Builder.Default
    private Boolean isIncluded = true;

    @Builder.Default
    private PlanCapabilityStatus status = PlanCapabilityStatus.ACTIVE;
}
