package com.hyrrapp.common.iam.pam;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

import static com.hyrrapp.common.iam.pam.PrivilegedAccessModels.ApprovalDecision;

@Entity
@Table(name = "iam_privileged_approvals", uniqueConstraints = @UniqueConstraint(
        name = "uk_pam_approval_session_approver", columnNames = {"session_id", "approver_id"}))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PrivilegedApprovalEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false)
    private Long sessionId;

    @Column(name = "approver_id", nullable = false)
    private Long approverId;

    @Column(name = "approver_role", nullable = false, length = 40)
    private String approverRole;

    @Column(name = "is_security_governance", nullable = false)
    private boolean securityGovernance;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ApprovalDecision decision;

    @Column(nullable = false, length = 500)
    private String justification;

    @Column(name = "intent_digest", nullable = false, length = 128)
    private String intentDigest;

    @Column(name = "decided_at", nullable = false)
    private Instant decidedAt;
}
