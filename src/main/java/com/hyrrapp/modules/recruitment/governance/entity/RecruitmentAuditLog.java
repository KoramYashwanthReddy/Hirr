package com.hyrrapp.modules.recruitment.governance.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Append-only, tamper-resistant recruitment audit log (Module 33).
 * Represents immutable compliance and security audit records with cryptographic hash chaining.
 */
@Entity
@Table(name = "recruitment_audit_logs", indexes = {
        @Index(name = "idx_rec_audit_tenant_time", columnList = "tenant_id, timestamp"),
        @Index(name = "idx_rec_audit_resource", columnList = "resource_type, resource_id"),
        @Index(name = "idx_rec_audit_event_type", columnList = "event_type, timestamp"),
        @Index(name = "idx_rec_audit_correlation", columnList = "correlation_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecruitmentAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", updatable = false)
    private Long id;

    @Column(name = "event_ref", nullable = false, unique = true, length = 64, updatable = false)
    private String eventRef;

    @Column(name = "event_type", nullable = false, length = 64, updatable = false)
    private String eventType;

    @Column(name = "actor_type", nullable = false, length = 32, updatable = false)
    private String actorType;

    @Column(name = "actor_id", updatable = false)
    private Long actorId;

    @Column(name = "actor_email", nullable = false, length = 120, updatable = false)
    private String actorEmail;

    @Column(name = "service_identity", length = 64, updatable = false)
    private String serviceIdentity;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private Long tenantId;

    @Column(name = "resource_type", nullable = false, length = 64, updatable = false)
    private String resourceType;

    @Column(name = "resource_id", nullable = false, updatable = false)
    private Long resourceId;

    @Column(name = "action", nullable = false, length = 64, updatable = false)
    private String action;

    @Column(name = "outcome", nullable = false, length = 32, updatable = false)
    private String outcome;

    @Column(name = "data_classification", nullable = false, length = 32, updatable = false)
    @Builder.Default
    private String dataClassification = "INTERNAL";

    @Column(name = "details", length = 1000, updatable = false)
    private String details;

    @Column(name = "sanitized_metadata", columnDefinition = "TEXT", updatable = false)
    private String sanitizedMetadata;

    @Column(name = "ip_address", length = 45, updatable = false)
    private String ipAddress;

    @Column(name = "correlation_id", length = 64, updatable = false)
    private String correlationId;

    @Column(name = "trace_id", length = 64, updatable = false)
    private String traceId;

    @Column(name = "integrity_hash", length = 64, updatable = false)
    private String integrityHash;

    @Column(name = "previous_hash", length = 64, updatable = false)
    private String previousHash;

    @Column(name = "timestamp", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime timestamp = LocalDateTime.now();
}

