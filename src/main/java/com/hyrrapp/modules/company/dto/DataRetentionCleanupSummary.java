package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DataRetentionCleanupSummary {

    private String executionId;
    private String triggeredBy;
    private LocalDateTime executedAt;
    private long durationMs;
    private int expiredExportsPurged;
    private int completedJobsPurged;
    private int deadLetteredJobsPurged;
    private int processedSyncEventsPurged;
    private int quarantinedDocPayloadsScrubbed;
    private String status;
    private String message;
}
