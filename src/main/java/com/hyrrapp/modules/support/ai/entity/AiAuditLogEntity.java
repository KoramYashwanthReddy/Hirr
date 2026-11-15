package com.hyrrapp.modules.support.ai.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_ai_audit_logs",
        indexes = {
                @Index(name = "idx_saial_action_type", columnList = "action_type"),
                @Index(name = "idx_saial_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiAuditLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "action_type", nullable = false, length = 64)
    private String actionType; // CONFIG_UPDATED, PRIVACY_POLICY_UPDATED, DIAGNOSTIC_TRIGGERED, AI_TOGGLED

    @Column(name = "entity_type", nullable = false, length = 64)
    private String entityType; // PROVIDER_CONFIG, PRIVACY_POLICY, SYSTEM

    @Column(name = "entity_id", nullable = false, length = 64)
    private String entityId;

    @Column(name = "actor_user_id", nullable = false, length = 64)
    private String actorUserId;

    @Column(name = "actor_name", length = 255)
    private String actorName;

    @Column(name = "details", columnDefinition = "TEXT")
    private String details;

    @Column(name = "ip_address", length = 64)
    private String ipAddress;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

