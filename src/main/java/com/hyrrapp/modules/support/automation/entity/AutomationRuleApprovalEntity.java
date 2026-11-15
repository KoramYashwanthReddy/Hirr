package com.hyrrapp.modules.support.automation.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "aut_rule_approvals")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AutomationRuleApprovalEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "approval_id", nullable = false, unique = true, length = 64)
    private String approvalId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rule_id", referencedColumnName = "rule_id", nullable = false)
    private AutomationRuleEntity rule;

    @Column(name = "version_number", nullable = false)
    private int versionNumber;

    @Column(name = "decision", nullable = false, length = 32)
    private String decision; // APPROVED, REJECTED

    @Column(name = "approver_id", nullable = false)
    private Long approverId;

    @Column(name = "approver_name", nullable = false, length = 128)
    private String approverName;

    @Column(name = "comments", columnDefinition = "TEXT")
    private String comments;

    @Column(name = "decided_at", nullable = false)
    private LocalDateTime decidedAt;
}

