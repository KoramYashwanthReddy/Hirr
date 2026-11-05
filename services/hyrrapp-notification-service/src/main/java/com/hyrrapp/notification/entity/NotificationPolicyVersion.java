package com.hyrrapp.notification.entity;

import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator.CommunicationPurpose;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Module 17: Immutable Notification Policy Version History Entity (notification_policy_versions).
 *
 * Preserves every draft, active, superseded, and rolled-back version of a NotificationPolicy
 * with full actor, reason, and rollback lineage.
 */
@Entity
@Table(
        name = "notification_policy_versions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_notif_policy_ver", columnNames = {"policy_id", "version_number"})
        },
        indexes = {
                @Index(name = "idx_notif_policy_ver_key", columnList = "policy_key, version_number"),
                @Index(name = "idx_notif_policy_ver_status", columnList = "policy_id, status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationPolicyVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_id", nullable = false)
    private Long policyId;

    @Column(name = "policy_key", nullable = false, length = 100)
    private String policyKey;

    @Column(name = "version_number", nullable = false)
    private Integer versionNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private PolicyLifecycleStatus status;

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Column(name = "description", length = 1000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope_type", nullable = false, length = 40)
    private PolicyScopeType scopeType;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_purpose", length = 60)
    private CommunicationPurpose targetPurpose;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_notification_type", length = 60)
    private NotificationType targetNotificationType;

    @Column(name = "precedence", nullable = false)
    private Integer precedence;

    @Enumerated(EnumType.STRING)
    @Column(name = "action_outcome", nullable = false, length = 30)
    private PolicyDecisionOutcome actionOutcome;

    @Enumerated(EnumType.STRING)
    @Column(name = "assigned_priority", nullable = false, length = 20)
    private NotificationPriority assignedPriority;

    @Enumerated(EnumType.STRING)
    @Column(name = "min_priority", length = 20)
    private NotificationPriority minPriority;

    @Enumerated(EnumType.STRING)
    @Column(name = "max_priority", length = 20)
    private NotificationPriority maxPriority;

    @Column(name = "allowed_channels_csv", nullable = false, length = 200)
    private String allowedChannelsCsv;

    @Column(name = "eligible_recipient_categories_csv", nullable = false, length = 300)
    private String eligibleRecipientCategoriesCsv;

    @Column(name = "effective_from")
    private LocalDateTime effectiveFrom;

    @Column(name = "effective_until")
    private LocalDateTime effectiveUntil;

    @Column(name = "change_reason", length = 500)
    private String changeReason;

    @Column(name = "restored_from_version")
    private Integer restoredFromVersion;

    @Column(name = "actor_id", length = 120)
    private String actorId;

    @Column(name = "actor_role", length = 60)
    private String actorRole;

    @Column(name = "correlation_id", length = 120)
    private String correlationId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "activated_at")
    private LocalDateTime activatedAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}

