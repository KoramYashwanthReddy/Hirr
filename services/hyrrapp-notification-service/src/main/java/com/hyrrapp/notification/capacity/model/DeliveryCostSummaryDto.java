package com.hyrrapp.notification.capacity.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeliveryCostSummaryDto {

    private LocalDateTime billingPeriodStart;
    private LocalDateTime billingPeriodEnd;
    private String currency;
    private long totalDeliveredNotifications;
    private long totalFailedNotifications;
    private long totalRetryAttempts;
    private double measuredProviderCostUsd;
    private double allocatedComputeCostUsd;
    private double allocatedDatabaseCostUsd;
    private double totalNotificationOperatingCostUsd;
    private double costPerSuccessfulNotificationUsd;
    private double costPer1000SuccessfulNotificationsUsd;
    private double retryCostOverheadUsd;
    private double retryOverheadPercent;

    @Builder.Default
    private Map<String, Double> costByProvider = new HashMap<>();

    @Builder.Default
    private Map<String, Double> costByChannel = new HashMap<>();
}

