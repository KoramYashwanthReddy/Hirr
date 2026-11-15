package com.hyrrapp.modules.support.incident.review.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "corrective_preventive_actions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_cpa_ref", columnNames = {"action_reference"})
        },
        indexes = {
                @Index(name = "idx_cpa_ref", columnList = "action_reference"),
                @Index(name = "idx_cpa_review_id", columnList = "review_id"),
                @Index(name = "idx_cpa_finding_id", columnList = "finding_id"),
                @Index(name = "idx_cpa_owner", columnList = "owner_user_id"),
                @Index(name = "idx_cpa_status", columnList = "status"),
                @Index(name = "idx_cpa_due_date", columnList = "due_date ASC"),
                @Index(name = "idx_cpa_category", columnList = "action_category")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CorrectivePreventiveActionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "action_reference", nullable = false, unique = true, length = 64)
    private String actionReference;

    @Column(name = "review_id", nullable = false)
    private Long reviewId;

    @Column(name = "review_reference", length = 64)
    private String reviewReference;

    @Column(name = "finding_id")
    private Long findingId;

    @Column(name = "finding_reference", length = 64)
    private String findingReference;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "rationale", columnDefinition = "TEXT")
    private String rationale;

    @Column(name = "action_category", nullable = false, length = 64)
    @Builder.Default
    private String actionCategory = "CORRECTIVE";

    @Column(name = "priority", nullable = false, length = 32)
    @Builder.Default
    private String priority = "MEDIUM";

    @Column(name = "owner_user_id", length = 64)
    private String ownerUserId;

    @Column(name = "owner_name", length = 255)
    private String ownerName;

    @Column(name = "owner_email", length = 255)
    private String ownerEmail;

    @Column(name = "responsible_department", length = 128)
    private String responsibleDepartment;

    @Column(name = "due_date")
    private LocalDateTime dueDate;

    @Column(name = "tracking_ticket_url", length = 512)
    private String trackingTicketUrl;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "status", nullable = false, length = 64)
    @Builder.Default
    private String status = "PENDING_ASSIGNMENT";

    @Column(name = "blocker_reason", columnDefinition = "TEXT")
    private String blockerReason;

    @Column(name = "implementation_notes", columnDefinition = "TEXT")
    private String implementationNotes;

    @Column(name = "completion_evidence_summary", columnDefinition = "TEXT")
    private String completionEvidenceSummary;

    @Column(name = "is_mandatory_for_review_closure", nullable = false)
    @Builder.Default
    private Boolean isMandatoryForReviewClosure = true;

    @Column(name = "verifier_user_id", length = 64)
    private String verifierUserId;

    @Column(name = "verifier_name", length = 255)
    private String verifierName;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @Column(name = "verification_outcome", length = 64)
    @Builder.Default
    private String verificationOutcome = "NOT_YET_VERIFIED";

    @Column(name = "verification_notes", columnDefinition = "TEXT")
    private String verificationNotes;

    @Column(name = "requires_rework")
    @Builder.Default
    private Boolean requiresRework = false;

    @Column(name = "rework_guidance", columnDefinition = "TEXT")
    private String reworkGuidance;

    @Column(name = "residual_risk_level", length = 32)
    @Builder.Default
    private String residualRiskLevel = "LOW";

    @Column(name = "created_by_user_id", length = 64)
    private String createdByUserId;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    // Aliases
    public String getActionType() {
        return actionCategory;
    }

    public void setActionType(String type) {
        this.actionCategory = type;
    }

    public String getTargetDepartment() {
        return responsibleDepartment;
    }

    public void setTargetDepartment(String dept) {
        this.responsibleDepartment = dept;
    }

    public String getEvidenceOfCompletion() {
        return completionEvidenceSummary;
    }

    public void setEvidenceOfCompletion(String evidence) {
        this.completionEvidenceSummary = evidence;
    }

    public String getVerifiedByUserId() {
        return verifierUserId;
    }

    public void setVerifiedByUserId(String id) {
        this.verifierUserId = id;
    }

    public String getEffectiveness() {
        return verificationOutcome;
    }

    public void setEffectiveness(String outcome) {
        this.verificationOutcome = outcome;
    }
}
