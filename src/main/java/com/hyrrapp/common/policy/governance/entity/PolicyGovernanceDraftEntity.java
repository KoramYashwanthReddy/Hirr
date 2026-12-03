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
@Table(name = "iam_policy_governance_drafts")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PolicyGovernanceDraftEntity {
    @Id
    @Column(name = "id", length = 64)
    private String id;

    @Column(name = "policy_id", nullable = false, length = 120)
    private String policyId;

    @Column(name = "company_id")
    private Long companyId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "definition_snapshot", nullable = false)
    private String definitionSnapshot;

    @Column(name = "justification", nullable = false, columnDefinition = "TEXT")
    private String justification;

    @Column(name = "parent_version_id", length = 64)
    private String parentVersionId;

    @Column(name = "revision", nullable = false)
    @Builder.Default
    private Long revision = 0L;

    @Column(name = "author_id")
    private Long authorId;

    @Column(name = "withdrawn", nullable = false)
    @Builder.Default
    private boolean withdrawn = false;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();
}
