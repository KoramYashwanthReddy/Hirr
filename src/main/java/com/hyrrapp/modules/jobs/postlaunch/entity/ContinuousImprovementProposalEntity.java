package com.hyrrapp.modules.jobs.postlaunch.entity;

import com.hyrrapp.modules.jobs.postlaunch.enums.ProposalStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Continuous Improvement Proposal entity for governed evolution of Trusted Job Search (Module 50).
 */
@Entity
@Table(
        name = "continuous_improvement_proposals",
        indexes = {
                @Index(name = "idx_cip_ref", columnList = "proposal_ref", unique = true),
                @Index(name = "idx_cip_status", columnList = "status"),
                @Index(name = "idx_cip_author", columnList = "author_email"),
                @Index(name = "idx_cip_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ContinuousImprovementProposalEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "proposal_ref", nullable = false, unique = true, length = 50)
    private String proposalRef;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "problem_statement", nullable = false, length = 4000)
    private String problemStatement;

    @Column(name = "supporting_evidence", nullable = false, length = 2000)
    private String supportingEvidence;

    @Column(name = "affected_functionality", nullable = false, length = 100)
    private String affectedFunctionality;

    @Column(name = "expected_benefit", nullable = false, length = 2000)
    private String expectedBenefit;

    @Column(name = "proposed_change", nullable = false, length = 4000)
    private String proposedChange;

    @Column(name = "risk_assessment", nullable = false, length = 2000)
    private String riskAssessment;

    @Column(name = "acceptance_criteria", nullable = false, length = 2000)
    private String acceptanceCriteria;

    @Column(name = "author_email", nullable = false, length = 150)
    private String authorEmail;

    @Column(name = "reviewer_email", length = 150)
    private String reviewerEmail;

    @Column(name = "decision_rationale", length = 2000)
    private String decisionRationale;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default
    private ProposalStatus status = ProposalStatus.DRAFT;

    @Column(name = "implementation_reference", length = 500)
    private String implementationReference;

    @Column(name = "validation_outcome", length = 2000)
    private String validationOutcome;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) this.createdAt = now;
        if (this.updatedAt == null) this.updatedAt = now;
        if (this.status == null) this.status = ProposalStatus.DRAFT;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

