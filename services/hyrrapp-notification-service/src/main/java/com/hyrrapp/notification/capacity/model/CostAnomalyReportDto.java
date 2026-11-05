package com.hyrrapp.notification.capacity.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CostAnomalyReportDto {

    private boolean anomalyDetected;
    private double currentCostPer1000;
    private double baselineCostPer1000;
    private double costInflationPercent;
    private double thresholdCostPer1000;
    private String anomalyReason;
    private Instant evaluatedAt;

    @Builder.Default
    private List<String> highCostTenants = new ArrayList<>();
}

