package com.hyrrapp.modules.calendar.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.calendar.entity.CalendarProvider;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CalendarOperationsDashboardDto {

    private String operationalStatus; // OPERATIONAL, DEGRADED, DOWN

    private long totalEventsCount;

    private long pendingRemindersCount;

    private long failedRemindersCount;

    private int schedulerConsecutiveFailures;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime lastSchedulerRun;

    private int targetRtoMinutes;

    private int targetRpoMinutes;

    private String disasterRecoveryTier;

    private boolean backupIntegrityVerified;

    private Map<CalendarProvider, ProviderCircuitBreakerStateDto> circuitBreakers;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime timestamp;
}
