package com.hyrrapp.modules.billing.dto.publishing;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlanRetirementImpactDto {
    private Long planId;
    private String planCode;
    private long activeSubscriptionsCount;
    private int activeVersionsCount;
    private boolean hasActiveSubscriptions;
    private boolean canRetireDirectly;

    @Builder.Default
    private List<String> migrationRecommendations = new ArrayList<>();

    private String message;
}
