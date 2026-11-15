package com.hyrrapp.modules.support.notification.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationDashboardDto {
    private long totalNotifications;
    private long totalDeliveries;
    private long deliveredCount;
    private long failedCount;
    private long suppressedCount;
    private double deliverySuccessRatePercent;
    private Map<String, Long> notificationsByCategory;
    private Map<String, Long> deliveriesByChannel;
    private Map<String, Long> failuresByCategory;
}

