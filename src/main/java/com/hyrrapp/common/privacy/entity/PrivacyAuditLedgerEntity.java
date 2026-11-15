package com.hyrrapp.common.privacy.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "app_privacy_audit_ledger")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PrivacyAuditLedgerEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", length = 60, nullable = false, unique = true)
    private String eventId;

    @Column(name = "event_type", length = 60, nullable = false)
    private String eventType;

    @Column(name = "entity_type", length = 60, nullable = false)
    private String entityType;

    @Column(name = "entity_identifier", length = 150, nullable = false)
    private String entityIdentifier;

    @Column(name = "actor_email", length = 150, nullable = false)
    private String actorEmail;

    @Column(name = "actor_role", length = 60, nullable = false)
    private String actorRole;

    @Column(name = "company_scope", length = 100, nullable = false)
    @Builder.Default
    private String companyScope = "GLOBAL";

    @Column(name = "action", length = 60, nullable = false)
    private String action;

    @Column(name = "status", length = 30, nullable = false)
    @Builder.Default
    private String status = "SUCCESS";

    @Column(name = "details_json", columnDefinition = "TEXT")
    private String detailsJson;

    @Column(name = "sha256_hash", length = 64, nullable = false)
    private String sha256Hash;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}

