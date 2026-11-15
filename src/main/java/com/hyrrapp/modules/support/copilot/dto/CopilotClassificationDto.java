package com.hyrrapp.modules.support.copilot.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CopilotClassificationDto {
    private String classificationId;
    private String ticketReference;
    private String companyId;
    private String recommendedCategory;
    private String recommendedProductArea;
    private String recommendedIssueType;
    private String potentialDuplicateTicketRef;
    private String recommendedQueue;
    private String recommendedSeverity;
    private String recommendedPriority;
    private String currentTicketPriority;
    private boolean priorityDowngradeBlocked;
    private String escalationRecommendation;
    private String rationale;
    private String decisionStatus; // PENDING, ACCEPTED, EDITED, REJECTED
    private String decidedBy;
    private Instant decidedAt;
    private String decisionNotes;
    private Instant createdAt;
}

