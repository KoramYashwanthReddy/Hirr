package com.hyrrapp.modules.support.copilot.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_ai_copilot_drafts")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CopilotDraftEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "draft_id", nullable = false, unique = true, length = 64)
    private String draftId;

    @Column(name = "ticket_reference", nullable = false, length = 64)
    private String ticketReference;

    @Column(name = "company_id", nullable = false, length = 128)
    private String companyId;

    @Column(name = "draft_content", nullable = false, columnDefinition = "TEXT")
    private String draftContent;

    @Column(name = "edited_content", columnDefinition = "TEXT")
    private String editedContent;

    @Column(name = "agent_instructions", columnDefinition = "TEXT")
    private String agentInstructions;

    @Column(name = "source_references_json", columnDefinition = "TEXT")
    private String sourceReferencesJson;

    @Column(name = "provider_id", nullable = false, length = 64)
    private String providerId;

    @Column(name = "model_id", nullable = false, length = 64)
    private String modelId;

    @Column(name = "prompt_template_version", nullable = false, length = 32)
    @Builder.Default
    private String promptTemplateVersion = "v1.0-module136";

    @Column(name = "validation_status", nullable = false, length = 32)
    @Builder.Default
    private String validationStatus = "PASSED";

    @Column(name = "internal_notes_scrubbed", nullable = false)
    @Builder.Default
    private boolean internalNotesScrubbed = true;

    @Column(name = "policy_warnings_json", columnDefinition = "TEXT")
    private String policyWarningsJson;

    @Column(name = "draft_status", nullable = false, length = 32)
    @Builder.Default
    private String draftStatus = "PENDING_REVIEW"; // PENDING_REVIEW, EDITED, APPROVED_AND_INSERTED, SENT_VIA_WORKFLOW, DISCARDED

    @Column(name = "requires_human_approval", nullable = false)
    @Builder.Default
    private boolean requiresHumanApproval = true;

    @Column(name = "dispatched_message_id", length = 128)
    private String dispatchedMessageId;

    @Column(name = "created_by", nullable = false, length = 128)
    private String createdBy;

    @Column(name = "reviewed_by", length = 128)
    private String reviewedBy;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (this.createdAt == null) this.createdAt = now;
        if (this.updatedAt == null) this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }
}

