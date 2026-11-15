package com.hyrrapp.common.closure.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "support_closure_audit_events")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportClosureAuditEntity {

    @Id
    @Column(name = "event_id", length = 64)
    private String eventId;

    @Column(name = "entity_type", length = 64, nullable = false)
    private String entityType;

    @Column(name = "entity_id", length = 64, nullable = false)
    private String entityId;

    @Column(name = "action", length = 64, nullable = false)
    private String action;

    @Column(name = "actor", length = 64, nullable = false)
    private String actor;

    @Column(name = "details", columnDefinition = "TEXT")
    private String details;

    @Column(name = "event_digest_sha256", length = 128, nullable = false)
    private String eventDigestSha256;

    @Column(name = "tenant_id", length = 64)
    private String tenantId;

    @Column(name = "created_at")
    private Instant createdAt;

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        if (tenantId == null) {
            tenantId = "GLOBAL";
        }
    }
}

