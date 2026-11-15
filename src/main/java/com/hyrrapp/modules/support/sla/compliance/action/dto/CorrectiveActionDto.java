package com.hyrrapp.modules.support.sla.compliance.action.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CorrectiveActionDto {

    private String id;
    private String investigationId;
    private String companyId;
    private String title;
    private String description;
    private CorrectiveActionCategory category;
    private CorrectiveActionPriority priority;
    private Long ownerUserId;
    private String ownerName;
    private String supportingTeamId;
    private String supportingTeamName;
    private Instant dueDate;
    private CorrectiveActionStatus status;
    private boolean overdue;
    private String progressNotes;
    private String blockers;
    private String completionNotes;
    private List<String> completionEvidenceReferences;
    private Instant completedAt;
    private Long verifierUserId;
    private String verifierName;
    private VerificationDecision verificationDecision;
    private String verificationNotes;
    private Instant verifiedAt;
    private Instant createdAt;
    private Instant updatedAt;
    private long version;
}

