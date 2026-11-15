package com.hyrrapp.modules.support.quality.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "sq_reviews")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QualityReviewEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "review_id", nullable = false, unique = true, length = 64)
    private String reviewId;

    @Column(name = "ticket_reference", nullable = false, length = 32)
    private String ticketReference;

    @Column(name = "ticket_id")
    private Long ticketId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "company_name")
    private String companyName;

    @Column(name = "agent_id", nullable = false)
    private Long agentId;

    @Column(name = "agent_name", length = 128)
    private String agentName;

    @Column(name = "reviewer_id", nullable = false)
    private Long reviewerId;

    @Column(name = "reviewer_name", length = 128)
    private String reviewerName;

    @Column(name = "form_id", nullable = false, length = 64)
    private String formId;

    @Column(name = "form_version", nullable = false)
    @Builder.Default
    private Integer formVersion = 1;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "ASSIGNED"; // DRAFT, ASSIGNED, IN_PROGRESS, SUBMITTED, UNDER_CALIBRATION, DISPUTED, APPROVED, REJECTED, CANCELLED

    @Column(name = "final_score")
    private Double finalScore;

    @Column(name = "passed")
    private Boolean passed;

    @Column(name = "critical_failure", nullable = false)
    @Builder.Default
    private Boolean criticalFailure = false;

    @Column(name = "critical_failure_reason", columnDefinition = "TEXT")
    private String criticalFailureReason;

    @Column(name = "resolution_accuracy", nullable = false, length = 32)
    @Builder.Default
    private String resolutionAccuracy = "ACCURATE"; // ACCURATE, PARTIALLY_ACCURATE, INACCURATE, INCONCLUSIVE, NOT_APPLICABLE

    @Column(name = "accuracy_notes", columnDefinition = "TEXT")
    private String accuracyNotes;

    @Column(name = "review_summary", columnDefinition = "TEXT")
    private String reviewSummary;

    @Column(name = "reviewer_notes", columnDefinition = "TEXT")
    private String reviewerNotes;

    @Column(name = "approver_id")
    private Long approverId;

    @Column(name = "approver_name", length = 128)
    private String approverName;

    @Column(name = "assigned_at", nullable = false)
    @Builder.Default
    private LocalDateTime assignedAt = LocalDateTime.now();

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "created_by_id", nullable = false)
    private Long createdById;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @OneToMany(mappedBy = "review", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<QualityCriterionResponseEntity> responses = new ArrayList<>();
}

