package com.hyrrapp.modules.support.copilot.dto;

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
public class CopilotDraftDto {
    private String draftId;
    private String ticketReference;
    private String companyId;
    private String draftContent;
    private String editedContent;
    private String agentInstructions;
    private List<String> sourceReferences;
    private String providerId;
    private String modelId;
    private String promptTemplateVersion;
    private String validationStatus;
    private boolean internalNotesScrubbed;
    private List<String> policyWarnings;
    private String draftStatus; // PENDING_REVIEW, EDITED, APPROVED_AND_INSERTED, SENT_VIA_WORKFLOW, DISCARDED
    private boolean requiresHumanApproval;
    private String dispatchedMessageId;
    private String createdBy;
    private String reviewedBy;
    private Instant approvedAt;
    private Instant createdAt;
    private Instant updatedAt;
}

