package com.hyrrapp.modules.integration.consent.entity;

import com.hyrrapp.modules.integration.consent.model.ConsentStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Immutable audit trail and event ledger for integration consent transitions.
 */
@Entity
@Table(
        name = "integration_consent_history",
        indexes = {
                @Index(name = "idx_consent_hist_consent_id", columnList = "consent_id"),
                @Index(name = "idx_consent_hist_instance_id", columnList = "instance_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IntegrationConsentHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "consent_id", nullable = false)
    private Long consentId;

    @Column(name = "instance_id", nullable = false)
    private Long instanceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", length = 30)
    private ConsentStatus previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false, length = 30)
    private ConsentStatus newStatus;

    @Column(name = "actor_id")
    private Long actorId;

    @Column(name = "actor_email", length = 150)
    private String actorEmail;

    @Column(name = "action", nullable = false, length = 50)
    private String action;

    @Column(name = "details", length = 1000)
    private String details;

    @Column(name = "granted_scopes_snapshot", length = 1000)
    private String grantedScopesSnapshot;

    @Column(name = "timestamp", nullable = false, updatable = false)
    private LocalDateTime timestamp;

    @PrePersist
    protected void onCreate() {
        if (this.timestamp == null) {
            this.timestamp = LocalDateTime.now();
        }
    }
}
