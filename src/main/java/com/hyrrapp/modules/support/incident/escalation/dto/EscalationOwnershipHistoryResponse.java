package com.hyrrapp.modules.support.incident.escalation.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EscalationOwnershipHistoryResponse {

    private Long id;
    private Long escalationId;
    private String previousOwnerId;
    private String previousOwnerName;
    private String newOwnerId;
    private String newOwnerName;
    private String newOwnerEmail;
    private String handoffType;
    private String handoffReason;
    private String handoffSummary;
    private String pendingTasks;
    private String requesterId;
    private String requesterName;
    private LocalDateTime assignedAt;
    private LocalDateTime acknowledgedAt;
    private Boolean isAcknowledged;
}

