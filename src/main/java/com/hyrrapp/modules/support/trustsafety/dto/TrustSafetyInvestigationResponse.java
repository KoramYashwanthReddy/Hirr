package com.hyrrapp.modules.support.trustsafety.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrustSafetyInvestigationResponse {

    private Long id;
    private String investigationReference;
    private String title;
    private String category;
    private String initialSummary;
    private String status;
    private String severity;
    private String priority;
    private String confidentialityLevel;
    private String reportingSource;
    private String assignedInvestigatorId;
    private String assignedInvestigatorName;
    private String assignedTeamId;
    private String assignedTeamName;
    private LocalDateTime assignedAt;
    private LocalDateTime dueDate;
    private Boolean isOverdue;
    private Boolean escalated;
    private LocalDateTime escalatedAt;
    private String escalationReason;
    private String escalatedById;
    private String escalatedToRole;
    private String resolutionSummary;
    private String closureReason;
    private LocalDateTime closedAt;
    private String closedById;
    private String closedByName;
    private LocalDateTime reopenedAt;
    private String reopenedById;
    private String reopenedByName;
    private String reopeningReason;
    private String previousClosureReason;
    private String previousResolutionSummary;
    private Boolean hasConflictOfInterest;
    private String conflictDetails;
    private Boolean conflictOverrideApproved;
    private String conflictOverrideById;
    private String conflictOverrideByName;
    private String conflictOverrideReason;
    private String createdById;
    private String createdByName;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // Aggregate counts
    private long noteCount;
    private long relatedEntityCount;
    private long evidenceReferenceCount;
    private long assignmentHistoryCount;
}

