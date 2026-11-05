package com.hyrrapp.modules.messaging.reliability.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReplayResultDto {
    private String replayRequestId;
    private String dlqId;
    private String eventId;
    private String eventType;
    private boolean dryRun;
    private boolean eligible;
    private String status;
    private String message;
    private List<String> potentialSideEffects;
    private int replayedCount;
    private int skippedCount;
    private int failedCount;
    private LocalDateTime executedAt;
    private String executedBy;
}

