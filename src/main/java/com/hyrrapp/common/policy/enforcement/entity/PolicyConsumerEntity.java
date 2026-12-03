package com.hyrrapp.common.policy.enforcement.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Table(name = "iam_policy_consumers")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PolicyConsumerEntity {
    @Id
    @Column(name = "id", length = 64)
    private String id;

    @Column(name = "service_name", nullable = false, length = 120)
    private String serviceName;

    @Column(name = "domain_id", nullable = false, length = 80)
    private String domainId;

    @Column(name = "evaluator_version", nullable = false, length = 32)
    private String evaluatorVersion;

    @Column(name = "adapter_id", length = 64)
    private String adapterId;

    @Column(name = "adapter_version", nullable = false, length = 32)
    private String adapterVersion;

    @Column(name = "expected_release_id", length = 64)
    private String expectedReleaseId;

    @Column(name = "acknowledged_release_id", length = 64)
    private String acknowledgedReleaseId;

    @Column(name = "acknowledged_sequence", nullable = false)
    @Builder.Default
    private Long acknowledgedSequence = 0L;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "acknowledged_digest", length = 64, columnDefinition = "CHAR(64)")
    private String acknowledgedDigest;

    @Column(name = "policy_revision", nullable = false)
    @Builder.Default
    private Long policyRevision = 0L;

    @Column(name = "security_revision", nullable = false)
    @Builder.Default
    private Long securityRevision = 0L;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "last_acknowledged_at")
    private Instant lastAcknowledgedAt;

    @Column(name = "last_reconciled_at")
    private Instant lastReconciledAt;

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}
