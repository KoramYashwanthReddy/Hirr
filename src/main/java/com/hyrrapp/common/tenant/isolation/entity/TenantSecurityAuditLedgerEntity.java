package com.hyrrapp.common.tenant.isolation.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "tenant_security_audit_ledger")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantSecurityAuditLedgerEntity {

    @Id
    @Column(name = "audit_id", length = 64)
    private String auditId;

    @Column(name = "event_type", length = 64, nullable = false)
    private String eventType;

    @Column(name = "actor_id")
    private Long actorId;

    @Column(name = "actor_email", length = 128, nullable = false)
    private String actorEmail;

    @Column(name = "source_tenant_id")
    private Long sourceTenantId;

    @Column(name = "target_tenant_id", nullable = false)
    private Long targetTenantId;

    @Column(name = "resource_type", length = 64, nullable = false)
    private String resourceType;

    @Column(name = "resource_id", length = 128, nullable = false)
    private String resourceId;

    @Column(name = "outcome", length = 32, nullable = false)
    private String outcome; // DENIED, BLOCKED, GRANTED, AUTHORIZED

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

