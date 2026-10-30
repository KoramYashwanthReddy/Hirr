package com.hyrrapp.modules.billing.planbuilder.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SavePlanConfigurationRequest {

    @NotNull(message = "Plan ID is required")
    private Long planId;

    private Long version;

    @Builder.Default
    private List<PlanFeatureConfigurationItemDto> features = new ArrayList<>();
}

