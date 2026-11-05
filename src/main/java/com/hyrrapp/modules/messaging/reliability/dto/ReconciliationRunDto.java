package com.hyrrapp.modules.messaging.reliability.dto;

import com.hyrrapp.modules.messaging.reliability.enums.ReconciliationStatus;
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
public class ReconciliationRunDto {
    private Long id;
    private String runId;
    private String scope;
    private String tenantId;
    private ReconciliationStatus status;
    private LocalDateTime checkpointTimestamp;
    private Long recordsInspected;
    private Long consistentCount;
    private Long inconsistentCount;
    private Long repairedCount;
    private Long unresolvedCount;
    private String initiatedBy;
    private String justification;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private String errorMessage;
    private List<ReconciliationItemDto> items;
}

