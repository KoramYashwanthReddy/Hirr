package com.hyrrapp.modules.calendar.dto;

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
public class CalendarOperationalHealthDto {

    // Notification / Reminder Delivery
    private long totalReminders;
    private long sentReminders;
    private long failedReminders;
    private long pendingReminders;
    private double reminderDeliveryRate;

    // External Calendar Synchronization
    private long totalSyncConnections;
    private long activeSyncConnections;
    private long failedSyncConnections;
    private long totalSyncOperations;
    private long successfulSyncOperations;
    private long failedSyncOperations;
    private double syncSuccessRate;

    // Provider breakdown: Google, Outlook, etc.
    @Builder.Default
    private List<ProviderSyncMetricDto> providerMetrics = new ArrayList<>();

    // Workflow Engine / Automations
    private long totalAutomationExecutions;
    private long successfulAutomationExecutions;
    private long failedAutomationExecutions;
    private long retriedAutomationExecutions;
    private double automationSuccessRate;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProviderSyncMetricDto {
        private String provider;
        private long connectionCount;
        private long successCount;
        private long failureCount;
        private double healthRate;
    }
}
