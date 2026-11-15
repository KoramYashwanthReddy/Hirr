package com.hyrrapp.common.secrets.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "app_secrets_security_audit_ledger")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SecretsSecurityAuditLedgerEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", length = 80, nullable = false, unique = true)
    private String eventId;

    @Column(name = "secret_key", length = 120, nullable = false)
    private String secretKey;

    @Column(name = "action", length = 60, nullable = false)
    private String action;

    @Column(name = "actor_username", length = 100, nullable = false)
    private String actorUsername;

    @Column(name = "actor_role", length = 80, nullable = false)
    private String actorRole;

    @Column(name = "ip_address", length = 60)
    private String ipAddress;

    @Column(name = "outcome", length = 40, nullable = false)
    private String outcome; // SUCCESS, DENIED, FAILED

    @Column(name = "details", columnDefinition = "TEXT")
    private String details;

    @Column(name = "payload_sha256", length = 64, nullable = false)
    private String payloadSha256;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) createdAt = Instant.now();
    }
}

