package com.hyrrapp.common.policy.governance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Table(name = "iam_policy_governance_approvals")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PolicyGovernanceApprovalEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "version_id", nullable = false, length = 64)
    private String versionId;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "definition_digest", nullable = false, length = 64, columnDefinition = "CHAR(64)")
    private String definitionDigest;

    @Column(name = "approver_id", nullable = false)
    private Long approverId;

    @Column(name = "approved_at", nullable = false)
    @Builder.Default
    private Instant approvedAt = Instant.now();

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "invalidated", nullable = false)
    @Builder.Default
    private boolean invalidated = false;

    @Column(name = "invalidated_at")
    private Instant invalidatedAt;
}
