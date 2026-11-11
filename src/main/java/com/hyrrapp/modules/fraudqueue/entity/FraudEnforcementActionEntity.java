package com.hyrrapp.modules.fraudqueue.entity;

import com.hyrrapp.modules.fraudqueue.model.EnforcementActionType;
import com.hyrrapp.modules.fraudqueue.model.EnforcementScope;
import com.hyrrapp.modules.fraudqueue.model.EnforcementStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "fraud_enforcement_actions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FraudEnforcementActionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "action_reference", nullable = false, unique = true, length = 64)
    private String actionReference;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "case_id", nullable = false)
    private FraudInvestigationCaseEntity investigationCase;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "action_type", nullable = false, length = 64)
    private EnforcementActionType actionType;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope", nullable = false, length = 64)
    @Builder.Default
    private EnforcementScope scope = EnforcementScope.REFERRAL_SUBMISSION;

    @Column(name = "target_id", nullable = false, length = 128)
    private String targetId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private EnforcementStatus status = EnforcementStatus.PROPOSED;

    @Column(name = "requires_dual_control", nullable = false)
    @Builder.Default
    private Boolean requiresDualControl = true;

    @Column(name = "policy_basis", nullable = false, length = 255)
    private String policyBasis;

    @Column(name = "justification", nullable = false, columnDefinition = "TEXT")
    private String justification;

    @Column(name = "proposer_user_id", nullable = false)
    private Long proposerUserId;

    @CreationTimestamp
    @Column(name = "proposed_at", nullable = false, updatable = false)
    private LocalDateTime proposedAt;

    @Column(name = "approver_user_id")
    private Long approverUserId;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "executed_at")
    private LocalDateTime executedAt;

    @Column(name = "execution_notes", columnDefinition = "TEXT")
    private String executionNotes;

    @Column(name = "rejection_reason", columnDefinition = "TEXT")
    private String rejectionReason;

    @Column(name = "revocation_reason", columnDefinition = "TEXT")
    private String revocationReason;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
