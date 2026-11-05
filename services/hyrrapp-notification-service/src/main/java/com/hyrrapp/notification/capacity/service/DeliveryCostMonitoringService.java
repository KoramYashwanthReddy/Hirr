package com.hyrrapp.notification.capacity.service;

import com.hyrrapp.notification.capacity.model.CostAnomalyReportDto;
import com.hyrrapp.notification.capacity.model.DeliveryCostSummaryDto;
import com.hyrrapp.notification.entity.NotificationChannel;

import java.time.LocalDateTime;

public interface DeliveryCostMonitoringService {

    DeliveryCostSummaryDto calculateDeliveryCostSummary(LocalDateTime from, LocalDateTime to);

    CostAnomalyReportDto detectCostAnomalies(double thresholdCostPer1000);

    void recordDeliveryCost(String providerId, NotificationChannel channel, double costUsd, boolean isRetry);
}

