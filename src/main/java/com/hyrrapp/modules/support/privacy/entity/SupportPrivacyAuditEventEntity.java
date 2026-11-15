package com.hyrrapp.modules.support.privacy.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "support_privacy_audit_events", indexes = {
    @Index(name = "idx_spae_event_id", columnList = "eventId"),
    @Index(name = "idx_spae_request_id", columnList = "requestId"),
    @Index(name = "idx_spae_policy_id", columnList = "policyId"),
    @Index(name = "idx_spae_hold_id", columnList = "holdId"),
    @Index(name = "idx_spae_company_scope", columnList = "companyScope"),
    @Index(name = "idx_spae_created_at", columnList = "createdAt")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportPrivacyAuditEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, length = 64)
    private String eventId;

    @Column(name = "request_id", length = 64)
    private String requestId;

    @Column(name = "policy_id", length = 64)
    private String policyId;

    @Column(name = "hold_id", length = 64)
    private String holdId;

    @Column(name = "event_type", nullable = false, length = 64)
    private String eventType; // REQUEST_CREATED, IDENTITY_VERIFIED, REQUEST_APPROVED, REQUEST_REJECTED, RETENTION_EVALUATED, RETENTION_EXECUTED, LEGAL_HOLD_CREATED, LEGAL_HOLD_RELEASED, PURGE_COMPLETED, PURGE_FAILED

    @Column(name = "actor_id", nullable = false, length = 64)
    private String actorId;

    @Column(name = "actor_email", nullable = false, length = 255)
    private String actorEmail;

    @Column(name = "actor_role", nullable = false, length = 64)
    private String actorRole;

    @Column(name = "company_scope", nullable = false, length = 128)
    private String companyScope;

    @Column(name = "action", nullable = false, length = 64)
    private String action;

    @Column(name = "status", nullable = false, length = 32)
    private String status; // SUCCESS, BLOCKED, FAILED, PARTIAL_FAILURE

    @Column(name = "details_json", columnDefinition = "TEXT")
    private String detailsJson;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}

