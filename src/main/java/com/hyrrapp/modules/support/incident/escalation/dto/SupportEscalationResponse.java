package com.hyrrapp.modules.support.incident.escalation.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportEscalationResponse {

    private Long id;
    private String escalationReference;
    private String caseId;
    private String caseReference;
    private String caseTitle;
    private Long incidentId;
    private String incidentReference;
    private String incidentStatus;
    private String incidentSeverity;
    private Long companyId;
    private String companyName;
    private String category;
    private String categoryDetails;
    private String reason;
    private String priority;
    private String status;
    private String requestingUserId;
    private String requestingUserName;
    private String requestingUserEmail;
    private String currentOwnerId;
    private String currentOwnerName;
    private String currentOwnerEmail;
    private String assignedManagerId;
    private String assignedManagerName;
    private String acknowledgementStatus;
    private LocalDateTime acknowledgedAt;
    private LocalDateTime targetAcknowledgementAt;
    private LocalDateTime targetResponseAt;
    private LocalDateTime targetResolutionAt;
    private Boolean isDeadlineBreached;
    private String breachedDeadlineType;
    private Boolean slaPaused;
    private String slaPauseReason;
    private String rejectionReason;
    private String cancellationReason;
    private String resolutionSummary;
    private LocalDateTime resolvedAt;
    private String resolvedById;
    private String resolvedByName;
    private String closureSummary;
    private LocalDateTime closedAt;
    private String closedById;
    private String closedByName;
    private String reopenReason;
    private LocalDateTime reopenedAt;
    private String reopenedById;
    private String reopenedByName;
    private Long version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // Associated collections
    private List<EscalationOwnershipHistoryResponse> ownershipHistory;
    private List<EscalationDeadlineResponse> deadlines;
    private List<EscalationNoteResponse> internalNotes;
    private List<EscalationDecisionResponse> decisions;
    private List<EscalationTimelineEventResponse> timelineEvents;
}

