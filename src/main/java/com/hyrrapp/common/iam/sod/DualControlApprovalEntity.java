package com.hyrrapp.common.iam.sod;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

import static com.hyrrapp.common.iam.sod.SodModels.ApprovalDecision;

@Entity
@Table(name = "iam_dual_control_approvals", uniqueConstraints = {
        @UniqueConstraint(name = "uk_dc_app_req_user", columnNames = {"request_id", "approver_id"}),
        @UniqueConstraint(name = "uk_dc_app_req_person", columnNames = {"request_id", "canonical_person_key"})
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DualControlApprovalEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "request_id", nullable = false) private Long requestId;
    @Column(name = "approver_id", nullable = false) private Long approverId;
    @Column(name = "canonical_person_key", nullable = false, length = 160) private String canonicalPersonKey;
    @Column(name = "approver_role", nullable = false, length = 40) private String approverRole;
    @Column(name = "is_security_governance", nullable = false) private boolean securityGovernance;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 16) private ApprovalDecision decision;
    @Column(nullable = false, length = 500) private String justification;
    @Column(name = "intent_digest", nullable = false, length = 128) private String intentDigest;
    @Column(name = "decided_at", nullable = false) private Instant decidedAt;
}
