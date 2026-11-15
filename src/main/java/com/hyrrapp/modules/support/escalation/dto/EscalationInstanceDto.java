package com.hyrrapp.modules.support.escalation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class EscalationInstanceDto {

    private String id;
    private String ticketReference;
    private String policyId;
    private int policyVersion;
    private int currentLevelNumber;
    private int maxLevelNumber;
    private EscalationState status;
    private EscalationTriggerType triggerType;
    private String triggerReason;
    private String triggerEventId;

    private String previousAssigneeId;
    private String previousAssigneeName;
    private String previousQueueId;

    private String currentAssigneeId;
    private String currentAssigneeName;
    private String currentQueueId;

    private EscalationTargetType currentTargetType;
    private String currentTargetId;

    private boolean fallbackUsed;
    private String fallbackReason;

    private String acknowledgedBy;
    private Instant acknowledgedAt;
    private Instant acknowledgementDeadline;

    private String initiatedBy;
    private int retryCount;
    private String lastErrorMessage;

    private Instant completedAt;
    private Instant cancelledAt;
    private Instant createdAt;
    private Instant updatedAt;
    private long version;
}

