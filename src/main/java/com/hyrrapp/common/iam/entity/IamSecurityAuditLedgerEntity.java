package com.hyrrapp.common.iam.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "iam_security_audit_ledger")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IamSecurityAuditLedgerEntity {

    @Id
    @Column(name = "audit_id", length = 64)
    private String auditId;

    @Column(name = "event_type", length = 64, nullable = false)
    private String eventType;

    @Column(name = "actor_id")
    private Long actorId;

    @Column(name = "actor_email", length = 128, nullable = false)
    private String actorEmail;

    @Column(name = "target_id")
    private Long targetId;

    @Column(name = "target_email", length = 128)
    private String targetEmail;

    @Column(name = "operation_scope", length = 64, nullable = false)
    private String operationScope;

    @Column(name = "outcome", length = 32, nullable = false)
    private String outcome; // SUCCESS, DENIED, BLOCKED, CHALLENGED

    @Column(name = "details", columnDefinition = "TEXT")
    private String details;

    @Column(name = "event_digest_sha256", length = 128, nullable = false)
    private String eventDigestSha256;

    @Column(name = "created_at")
    private Instant createdAt;

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) createdAt = Instant.now();
        if (outcome == null) outcome = "DENIED";
    }
}

