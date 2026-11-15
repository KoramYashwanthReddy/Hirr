package com.hyrrapp.modules.support.integration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationDashboardDto {
    private long totalIntegrations;
    private long activeIntegrations;
    private long suspendedIntegrations;
    private long revokedIntegrations;
    private long totalSubscriptions;
    private long totalDeliveries;
    private long successfulDeliveries;
    private long failedDeliveries;
    private double deliverySuccessRatePercent;
    private Map<String, Long> deliveriesByEventType;
    private Map<String, Long> deliveriesByStatus;
    private Map<String, Long> failuresByCategory;
}

