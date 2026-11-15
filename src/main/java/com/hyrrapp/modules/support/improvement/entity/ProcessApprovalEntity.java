package com.hyrrapp.modules.support.improvement.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "qip_process_approvals")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProcessApprovalEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "approval_id", nullable = false, unique = true, length = 64)
    private String approvalId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "initiative_id", referencedColumnName = "initiative_id", nullable = false)
    private ProcessInitiativeEntity initiative;

    @Column(name = "decision", nullable = false, length = 32)
    private String decision; // APPROVED, REJECTED, CONDITIONS_REQUIRED

    @Column(name = "approver_id", nullable = false)
    private Long approverId;

    @Column(name = "approver_name", length = 128)
    private String approverName;

    @Column(name = "decision_reason", nullable = false, columnDefinition = "TEXT")
    private String decisionReason;

    @Column(name = "conditions", columnDefinition = "TEXT")
    private String conditions;

    @Column(name = "decided_at", nullable = false)
    @Builder.Default
    private LocalDateTime decidedAt = LocalDateTime.now();
}

