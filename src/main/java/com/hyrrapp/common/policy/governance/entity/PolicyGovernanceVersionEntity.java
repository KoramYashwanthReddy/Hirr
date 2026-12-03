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
@Table(name = "iam_policy_governance_versions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PolicyGovernanceVersionEntity {
    @Id
    @Column(name = "id", length = 64)
    private String id;

    @Column(name = "policy_id", nullable = false, length = 120)
    private String policyId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "version_number", nullable = false)
    private Long versionNumber;

    @Column(name = "parent_version_id", length = 64)
    private String parentVersionId;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "definition_digest", nullable = false, length = 64, columnDefinition = "CHAR(64)")
    private String definitionDigest;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "definition_snapshot", nullable = false)
    private String definitionSnapshot;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "validation_evidence", nullable = false)
    private String validationEvidence;

    @Column(name = "change_risk", nullable = false, length = 32)
    private String changeRisk;

    @Column(name = "state", nullable = false, length = 32)
    private String state;

    @Column(name = "author_id")
    private Long authorId;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}
