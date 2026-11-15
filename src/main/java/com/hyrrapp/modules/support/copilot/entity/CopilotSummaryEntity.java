package com.hyrrapp.modules.support.copilot.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_ai_copilot_summaries")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CopilotSummaryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "summary_id", nullable = false, unique = true, length = 64)
    private String summaryId;

    @Column(name = "ticket_reference", nullable = false, length = 64)
    private String ticketReference;

    @Column(name = "company_id", nullable = false, length = 128)
    private String companyId;

    @Column(name = "reported_problem", nullable = false, columnDefinition = "TEXT")
    private String reportedProblem;

    @Column(name = "affected_functionality", nullable = false, length = 256)
    private String affectedFunctionality;

    @Column(name = "chronology_json", nullable = false, columnDefinition = "TEXT")
    private String chronologyJson;

    @Column(name = "attempted_troubleshooting", nullable = false, columnDefinition = "TEXT")
    private String attemptedTroubleshooting;

    @Column(name = "observed_errors", columnDefinition = "TEXT")
    private String observedErrors;

    @Column(name = "current_status", nullable = false, length = 64)
    private String currentStatus;

    @Column(name = "confirmed_findings", nullable = false, columnDefinition = "TEXT")
    private String confirmedFindings;

    @Column(name = "unresolved_questions", columnDefinition = "TEXT")
    private String unresolvedQuestions;

    @Column(name = "authorized_internal_notes_summary", columnDefinition = "TEXT")
    private String authorizedInternalNotesSummary;

    @Column(name = "suggested_next_steps", nullable = false, columnDefinition = "TEXT")
    private String suggestedNextSteps;

    @Column(name = "source_message_count", nullable = false)
    @Builder.Default
    private int sourceMessageCount = 0;

    @Column(name = "latest_source_message_id", length = 128)
    private String latestSourceMessageId;

    @Column(name = "source_references_json", columnDefinition = "TEXT")
    private String sourceReferencesJson;

    @Column(name = "is_stale", nullable = false)
    @Builder.Default
    private boolean stale = false;

    @Column(name = "provider_id", nullable = false, length = 64)
    private String providerId;

    @Column(name = "model_id", nullable = false, length = 64)
    private String modelId;

    @Column(name = "generation_mode", nullable = false, length = 64)
    @Builder.Default
    private String generationMode = "HYBRID_GROUNDED";

    @Column(name = "redaction_applied", nullable = false)
    @Builder.Default
    private boolean redactionApplied = true;

    @Column(name = "generated_by", nullable = false, length = 128)
    private String generatedBy;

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

