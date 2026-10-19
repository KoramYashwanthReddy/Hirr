package com.hyrrapp.modules.billing.capability.dto;

import com.hyrrapp.modules.billing.capability.PlanCapabilityStatus;
import com.hyrrapp.modules.billing.entitlement.EntitlementValueType;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlanCapabilityDto {

    private Long id;
    private Long planId;
    private Long planVersionId;
    private String featureCode;
    private String featureName;
    private EntitlementValueType valueType;
    private Boolean booleanValue;
    private Long numericLimit; // -1 for unlimited
    private Boolean isIncluded;
    private PlanCapabilityStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
