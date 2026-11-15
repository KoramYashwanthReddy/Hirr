package com.hyrrapp.modules.support.monitoring.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "support_investigation_audit_events")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InvestigationAuditEventEntity {

    @Id
    @Column(name = "audit_id", length = 64)
    private String auditId;

    @Column(name = "investigation_id", length = 64, nullable = false)
    private String investigationId;

    @Column(name = "action", length = 64, nullable = false)
    private String action;

    @Column(name = "performed_by", length = 100, nullable = false)
    private String performedBy;

    @Column(name = "details", columnDefinition = "TEXT")
    private String details;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) createdAt = Instant.now();
    }
}

