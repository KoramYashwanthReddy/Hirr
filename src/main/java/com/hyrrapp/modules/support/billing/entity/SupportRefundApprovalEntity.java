package com.hyrrapp.modules.support.billing.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "support_refund_approvals", indexes = {
        @Index(name = "idx_sra_reference", columnList = "approval_reference", unique = true),
        @Index(name = "idx_sra_request_id", columnList = "refund_request_id"),
        @Index(name = "idx_sra_decision", columnList = "decision"),
        @Index(name = "idx_sra_approver", columnList = "approver_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportRefundApprovalEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "approval_reference", nullable = false, unique = true, length = 100)
    private String approvalReference;

    @Column(name = "refund_request_id", nullable = false)
    private Long refundRequestId;

    @Column(name = "approval_level", nullable = false)
    @Builder.Default
    private Integer approvalLevel = 1;

    @Column(name = "approver_id", nullable = false, length = 100)
    private String approverId;

    @Column(name = "approver_name", nullable = false, length = 150)
    private String approverName;

    @Column(name = "approver_role", nullable = false, length = 100)
    private String approverRole;

    @Column(nullable = false, length = 30)
    private String decision; // APPROVED, REJECTED

    @Column(name = "decision_reason", nullable = false, columnDefinition = "TEXT")
    private String decisionReason;

    @Column(name = "policy_applied", length = 100)
    private String policyApplied;

    @Column(name = "decided_at", nullable = false)
    private LocalDateTime decidedAt;

    @PrePersist
    protected void onCreate() {
        if (decidedAt == null) decidedAt = LocalDateTime.now();
    }
}
