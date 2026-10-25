package com.hyrrapp.governance.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "governance_audit_logs")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GovernanceAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_ref", nullable = false, unique = true, length = 64)
    private String eventRef;

    @Column(name = "actor_id")
    private Long actorId;

    @Column(name = "actor_email", nullable = false, length = 100)
    private String actorEmail;

    @Column(name = "target_id")
    private Long targetId;

    @Column(name = "target_email", length = 100)
    private String targetEmail;

    @Column(nullable = false, length = 64)
    private String action;

    @Column(length = 64)
    private String category;

    @Column(nullable = false, length = 32)
    private String outcome;

    @Column(nullable = false, length = 32)
    private String severity;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    @Column(length = 1000)
    private String details;

    @Column(name = "sanitized_metadata", length = 2000)
    private String sanitizedMetadata;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @Column(name = "integrity_hash", nullable = false, length = 64)
    private String integrityHash;

    @Column(name = "previous_hash", nullable = false, length = 64)
    private String previousHash;

    @Column(nullable = false)
    private LocalDateTime timestamp;
}
