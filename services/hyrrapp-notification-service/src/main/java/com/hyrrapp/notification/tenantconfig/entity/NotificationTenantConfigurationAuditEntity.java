package com.hyrrapp.notification.tenantconfig.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Module 45: Immutable Tenant Notification Configuration Audit Entity.
 * Records all creations, updates, resets, and administrative overrides.
 */
@Entity
@Table(
        name = "notification_tenant_configuration_audits",
        indexes = {
                @Index(name = "idx_notif_tca_tenant", columnList = "tenant_id"),
                @Index(name = "idx_notif_tca_timestamp", columnList = "timestamp")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationTenantConfigurationAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "action", nullable = false, length = 50)
    private String action; // CREATE, UPDATE, RESET

    @Column(name = "actor", nullable = false, length = 100)
    private String actor;

    @Column(name = "previous_state_json", columnDefinition = "TEXT")
    private String previousStateJson;

    @Column(name = "new_state_json", columnDefinition = "TEXT")
    private String newStateJson;

    @Column(name = "reason", length = 500)
    private String reason;

    @Column(name = "revision")
    private Long revision;

    @Column(name = "correlation_id", length = 120)
    private String correlationId;

    @Column(name = "timestamp", nullable = false)
    @Builder.Default
    private LocalDateTime timestamp = LocalDateTime.now();

    @PrePersist
    protected void onCreate() {
        if (timestamp == null) {
            timestamp = LocalDateTime.now();
        }
    }
}

