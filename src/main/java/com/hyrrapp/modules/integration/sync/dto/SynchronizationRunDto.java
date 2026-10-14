package com.hyrrapp.modules.integration.sync.dto;

import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.sync.model.*;
import lombok.Builder;
import lombok.Getter;
import java.time.LocalDateTime;

@Getter @Builder
public class SynchronizationRunDto {
    private Long id; private Long instanceId; private String providerId; private IntegrationScope scope;
    private String operation; private SynchronizationTriggerType triggerType; private SynchronizationRunStatus status;
    private LocalDateTime startedAt, lastProgressAt, completedAt, nextRetryAt;
    private int pagesProcessed, retryCount; private long recordsDiscovered, recordsProcessed, recordsImported, recordsUpdated, recordsSkipped, recordsDuplicates, recordsConflicts, recordsFailed;
    private String errorCode, errorSummary, correlationId; private boolean recoveryAvailable;
}
