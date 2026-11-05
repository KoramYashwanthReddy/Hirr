package com.hyrrapp.notification.quality;

public interface NotificationQualityMetricsService {

    NotificationQualityMetricsResponse getQualityMetrics(String window, String fromStr, String toStr, Long tenantId);
}

