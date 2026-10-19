package com.hyrrapp.modules.calendar.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CalendarIntegrationHealthDto {

    private String overallStatus; // HEALTHY, DEGRADED, UNAVAILABLE, NOT_CONFIGURED
    private LocalDateTime timestamp;

    @Builder.Default
    private List<ProviderHealthDetailDto> providers = new ArrayList<>();

    private BackgroundJobHealthDto backgroundJobs;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProviderHealthDetailDto {
        private String provider; // GOOGLE_MEET, MICROSOFT_TEAMS, ZOOM, GOOGLE_CALENDAR, OUTLOOK
        private String displayName;
        private String status; // HEALTHY, DEGRADED, NOT_CONFIGURED
        private boolean configured;
        private long activeConnections;
        private long failedSyncCount;
        private LocalDateTime lastSyncTime;
        private String lastErrorCategory;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BackgroundJobHealthDto {
        private String reminderJobStatus; // HEALTHY, DEGRADED, IDLE
        private long pendingDueReminders;
        private long totalFailedReminders;
        private long totalSentReminders;
        private LocalDateTime lastExecutionTime;
        private int consecutiveFailures;
    }
}
