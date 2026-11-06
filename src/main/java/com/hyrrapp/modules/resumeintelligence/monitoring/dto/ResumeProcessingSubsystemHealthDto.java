package com.hyrrapp.modules.resumeintelligence.monitoring.dto;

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
public class ResumeProcessingSubsystemHealthDto {
    private String status; // UP, DEGRADED, DOWN
    private boolean databaseConnectivity;
    private long activeRunningWorkers;
    private long queuedBacklogCount;
    private long retryWaitCount;
    private long staleJobsCount;
    private LocalDateTime lastSuccessfulProcessingAt;

    @Builder.Default
    private List<String> warnings = new ArrayList<>();
}

