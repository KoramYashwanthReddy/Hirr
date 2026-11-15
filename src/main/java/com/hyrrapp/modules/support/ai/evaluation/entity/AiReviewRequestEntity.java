package com.hyrrapp.modules.support.ai.evaluation.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "support_ai_review_requests")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiReviewRequestEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "review_id", nullable = false, unique = true, length = 64)
    private String reviewId;

    @Column(name = "evaluation_id", nullable = false, length = 64)
    private String evaluationId;

    @Column(name = "ticket_reference", nullable = false, length = 64)
    private String ticketReference;

    @Column(name = "operation_type", nullable = false, length = 64)
    private String operationType;

    @Column(name = "company_id", length = 64)
    private String companyId;

    @Column(name = "policy_id", nullable = false, length = 64)
    private String policyId;

    @Column(name = "policy_version", nullable = false)
    @Builder.Default
    private Integer policyVersion = 1;

    @Column(name = "review_reason", nullable = false, length = 256)
    private String reviewReason;

    @Column(name = "priority", nullable = false, length = 32)
    @Builder.Default
    private String priority = "MEDIUM"; // LOW, MEDIUM, HIGH, URGENT

    @Column(name = "confidence_score")
    private Double confidenceScore;

    @Column(name = "proposed_output", nullable = false, columnDefinition = "TEXT")
    private String proposedOutput;

    @Column(name = "validation_warnings", columnDefinition = "TEXT")
    private String validationWarnings;

    @Column(name = "supporting_evidence", columnDefinition = "TEXT")
    private String supportingEvidence;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "PENDING"; // PENDING, ASSIGNED, IN_REVIEW, APPROVED, REJECTED, CHANGES_REQUESTED, CANCELLED

    @Column(name = "assigned_reviewer_id", length = 64)
    private String assignedReviewerId;

    @Column(name = "assigned_reviewer_name", length = 128)
    private String assignedReviewerName;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PreUpdate
    public void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

