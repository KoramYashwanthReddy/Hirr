package com.hyrrapp.common.policy.governance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
@Table(name = "iam_policy_governance_releases")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PolicyGovernanceReleaseEntity {
    @Id
    @Column(name = "id", length = 64)
    private String id;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "sequence_number", nullable = false)
    private Long sequenceNumber;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "manifest_digest", nullable = false, length = 64, columnDefinition = "CHAR(64)")
    private String manifestDigest;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "manifest", nullable = false)
    private String manifest;

    @Column(name = "state", nullable = false, length = 32)
    private String state;

    @Column(name = "rollback_source_id", length = 64)
    private String rollbackSourceId;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}
