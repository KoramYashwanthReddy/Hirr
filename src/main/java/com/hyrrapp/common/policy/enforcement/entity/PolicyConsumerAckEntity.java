package com.hyrrapp.common.policy.enforcement.entity;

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
@Table(name = "iam_policy_consumer_acks")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PolicyConsumerAckEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "consumer_id", nullable = false, length = 64)
    private String consumerId;

    @Column(name = "release_id", nullable = false, length = 64)
    private String releaseId;

    @Column(name = "sequence_number", nullable = false)
    private Long sequenceNumber;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "manifest_digest", nullable = false, length = 64, columnDefinition = "CHAR(64)")
    private String manifestDigest;

    @Column(name = "evaluator_version", nullable = false, length = 32)
    private String evaluatorVersion;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    @Column(name = "acknowledged_at", nullable = false)
    @Builder.Default
    private Instant acknowledgedAt = Instant.now();
}
