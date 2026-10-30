package com.hyrrapp.modules.recruitment.entity;

import com.hyrrapp.modules.recruitment.enums.ApprovalStatus;
import com.hyrrapp.modules.recruitment.enums.HiringDecisionActionType;
import com.hyrrapp.modules.recruitment.enums.HiringDecisionStatus;
import com.hyrrapp.modules.recruitment.enums.HiringDecisionType;
import com.hyrrapp.modules.recruitment.enums.HiringDecisionWorkflowStatus;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "hiring_decisions",
        indexes = {
                @Index(name = "idx_hd_app_id", columnList = "application_id"),
                @Index(name = "idx_hd_job_id", columnList = "job_id"),
                @Index(name = "idx_hd_company_id", columnList = "company_id"),
                @Index(name = "idx_hd_decision", columnList = "decision"),
                @Index(name = "idx_hd_approval_status", columnList = "approval_status"),
                @Index(name = "idx_hd_workflow_status", columnList = "workflow_status"),
                @Index(name = "idx_hd_is_superseded", columnList = "is_superseded")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HiringDecision {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "application_id", nullable = false)
    private Long applicationId;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "decision_maker_id", nullable = false)
    private Long decisionMakerId;

    @Column(name = "decision_maker_name", length = 150)
    private String decisionMakerName;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision", nullable = false, length = 50)
    @Builder.Default
    private HiringDecisionStatus decision = HiringDecisionStatus.PENDING_REVIEW;

    @Enumerated(EnumType.STRING)
    @Column(name = "workflow_status", length = 50)
    @Builder.Default
    private HiringDecisionWorkflowStatus workflowStatus = HiringDecisionWorkflowStatus.PENDING_APPROVAL;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision_type", length = 50)
    private HiringDecisionType decisionType;

    @Column(name = "recommendation", length = 50)
    private String recommendation;

    @Column(name = "rationale", length = 2000)
    private String rationale;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "requires_approval", nullable = false)
    @Builder.Default
    private Boolean requiresApproval = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "approval_status", nullable = false, length = 50)
    @Builder.Default
    private ApprovalStatus approvalStatus = ApprovalStatus.NOT_REQUIRED;

    @Column(name = "approver_id")
    private Long approverId;

    @Column(name = "approver_name", length = 150)
    private String approverName;

    @Column(name = "approval_notes", length = 1000)
    private String approvalNotes;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "is_override", nullable = false)
    @Builder.Default
    private Boolean isOverride = false;

    @Column(name = "override_reason", length = 1000)
    private String overrideReason;

    @Column(name = "original_decision", length = 50)
    private String originalDecision;

    @Column(name = "override_actor_id")
    private Long overrideActorId;

    @Column(name = "decided_at")
    private LocalDateTime decidedAt;

    // ─── MODULE 24 WORKFLOW EXTENSIONS ───
    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @Column(name = "submitted_by_user_id")
    private Long submittedByUserId;

    @Column(name = "is_superseded", nullable = false)
    @Builder.Default
    private Boolean isSuperseded = false;

    @Column(name = "superseded_by_id")
    private Long supersededById;

    @Column(name = "superseded_decision_id")
    private Long supersededDecisionId;

    @Column(name = "recommended_salary", precision = 15, scale = 2)
    private BigDecimal recommendedSalary;

    @Column(name = "recommended_currency", length = 10)
    private String recommendedCurrency;

    @Column(name = "recommended_title", length = 150)
    private String recommendedTitle;

    @Column(name = "evidence_summary", columnDefinition = "TEXT")
    private String evidenceSummary;

    @Column(name = "aggregate_evaluation_score", precision = 4, scale = 2)
    private BigDecimal aggregateEvaluationScore;

    @Column(name = "consensus_recommendation", length = 50)
    private String consensusRecommendation;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 1L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.decision == null) this.decision = HiringDecisionStatus.PENDING_REVIEW;
        if (this.approvalStatus == null) this.approvalStatus = ApprovalStatus.NOT_REQUIRED;
        if (this.requiresApproval == null) this.requiresApproval = false;
        if (this.isOverride == null) this.isOverride = false;
        if (this.isSuperseded == null) this.isSuperseded = false;
        if (this.workflowStatus == null) this.workflowStatus = HiringDecisionWorkflowStatus.PENDING_APPROVAL;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
