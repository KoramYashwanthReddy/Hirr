package com.hyrrapp.modules.support.analytics.forecasting.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CapacityScenarioRequest {

    @Builder.Default
    private Double throughputAdjustmentPercent = 0.0; // e.g. +20.0 or -10.0

    @Builder.Default
    private Integer additionalResolvers = 0; // e.g. +2 resolvers

    @Builder.Default
    private Double ticketsPerResolverPerDay = 6.0;

    @Builder.Default
    private Integer horizonDays = 14;

    private String companyId;
}

