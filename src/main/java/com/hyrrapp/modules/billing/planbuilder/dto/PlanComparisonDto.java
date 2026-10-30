package com.hyrrapp.modules.billing.planbuilder.dto;

import com.hyrrapp.modules.billing.catalog.EntitlementType;
import com.hyrrapp.modules.billing.catalog.FeatureCategory;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlanComparisonDto {
    private PlanSummaryDto planA;
    private PlanSummaryDto planB;
    @Builder.Default
    private List<PlanComparisonItemDto> comparisonItems = new ArrayList<>();

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class PlanComparisonItemDto {
        private String featureKey;
        private String displayName;
        private FeatureCategory category;
        private EntitlementType entitlementType;
        private Boolean planAEnabled;
        private Long planALimit;
        private Boolean planAUnlimited;
        private Boolean planBEnabled;
        private Long planBLimit;
        private Boolean planBUnlimited;
        private boolean isIdentical;
    }
}

