package com.hyrrapp.modules.support.copilot.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_ai_copilot_classifications")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CopilotClassificationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "classification_id", nullable = false, unique = true, length = 64)
    private String classificationId;

    @Column(name = "ticket_reference", nullable = false, length = 64)
    private String ticketReference;

    @Column(name = "company_id", nullable = false, length = 128)
    private String companyId;

    @Column(name = "recommended_category", nullable = false, length = 128)
    private String recommendedCategory;

    @Column(name = "recommended_product_area", nullable = false, length = 128)
    private String recommendedProductArea;

    @Column(name = "recommended_issue_type", nullable = false, length = 128)
    private String recommendedIssueType;

    @Column(name = "potential_duplicate_ticket_ref", length = 64)
    private String potentialDuplicateTicketRef;

    @Column(name = "recommended_queue", nullable = false, length = 128)
    private String recommendedQueue;

    @Column(name = "recommended_severity", nullable = false, length = 32)
    private String recommendedSeverity;

    @Column(name = "recommended_priority", nullable = false, length = 32)
    private String recommendedPriority;

    @Column(name = "current_ticket_priority", nullable = false, length = 32)
    private String currentTicketPriority;

    @Column(name = "priority_downgrade_blocked", nullable = false)
    @Builder.Default
    private boolean priorityDowngradeBlocked = false;

    @Column(name = "escalation_recommendation", length = 128)
    private String escalationRecommendation;

    @Column(name = "rationale", nullable = false, columnDefinition = "TEXT")
    private String rationale;

    @Column(name = "decision_status", nullable = false, length = 32)
    @Builder.Default
    private String decisionStatus = "PENDING"; // PENDING, ACCEPTED, EDITED, REJECTED

    @Column(name = "decided_by", length = 128)
    private String decidedBy;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @Column(name = "decision_notes", columnDefinition = "TEXT")
    private String decisionNotes;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }
}

