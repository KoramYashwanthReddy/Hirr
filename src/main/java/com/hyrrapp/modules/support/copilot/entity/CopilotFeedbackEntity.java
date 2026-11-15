package com.hyrrapp.modules.support.copilot.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_ai_copilot_feedback")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CopilotFeedbackEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "feedback_id", nullable = false, unique = true, length = 64)
    private String feedbackId;

    @Column(name = "ticket_reference", nullable = false, length = 64)
    private String ticketReference;

    @Column(name = "company_id", nullable = false, length = 128)
    private String companyId;

    @Column(name = "target_type", nullable = false, length = 64)
    private String targetType; // SUMMARY, RECOMMENDATION, DRAFT, MISSING_INFO, CLASSIFICATION

    @Column(name = "target_id", nullable = false, length = 64)
    private String targetId;

    @Column(name = "usefulness", nullable = false, length = 32)
    private String usefulness; // USEFUL, NOT_USEFUL

    @Column(name = "relevance", nullable = false, length = 32)
    private String relevance; // RELEVANT, IRRELEVANT

    @Column(name = "support_quality", nullable = false, length = 32)
    private String supportQuality; // SUPPORTED, INSUFFICIENTLY_SUPPORTED

    @Column(name = "correctness", nullable = false, length = 32)
    private String correctness; // CORRECT, INCORRECT

    @Column(name = "decision", nullable = false, length = 32)
    private String decision; // ACCEPTED, REJECTED

    @Column(name = "edited_before_use", nullable = false)
    @Builder.Default
    private boolean editedBeforeUse = false;

    @Column(name = "rejection_reason", columnDefinition = "TEXT")
    private String rejectionReason;

    @Column(name = "linked_source_refs_json", columnDefinition = "TEXT")
    private String linkedSourceRefsJson;

    @Column(name = "agent_id", nullable = false, length = 128)
    private String agentId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }
}

