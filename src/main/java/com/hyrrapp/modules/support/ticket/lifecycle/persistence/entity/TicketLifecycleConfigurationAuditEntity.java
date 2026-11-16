package com.hyrrapp.modules.support.ticket.lifecycle.persistence.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "support_ticket_lifecycle_config_audits")
@Getter
@Setter
@NoArgsConstructor
public class TicketLifecycleConfigurationAuditEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "audit_id", nullable = false, unique = true, length = 36)
    private String auditId;

    @Column(name = "configuration_type", nullable = false, length = 32)
    private String configurationType;

    @Column(name = "configuration_key", nullable = false, length = 64)
    private String configurationKey;

    @Column(name = "action", nullable = false, length = 32)
    private String action;

    @Column(name = "actor_user_id", nullable = false)
    private Long actorUserId;

    @Column(name = "actor_email", nullable = false, length = 255)
    private String actorEmail;

    @Column(name = "change_reason", nullable = false, length = 500)
    private String changeReason;

    @Column(name = "previous_configuration", columnDefinition = "TEXT")
    private String previousConfiguration;

    @Column(name = "new_configuration", nullable = false, columnDefinition = "TEXT")
    private String newConfiguration;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
