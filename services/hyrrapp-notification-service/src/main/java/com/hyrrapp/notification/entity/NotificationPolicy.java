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
 * Module 17: Notification Policy Master Entity (notification_policies).
 *
 * Represents a versioned, scoped notification policy definition with optimistic locking
 * (@Version lockVersion) to prevent concurrent administrative overwrite anomalies.
 */
@Entity
@Table(
        name = "notification_policies",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_notification_policy_key", columnNames = {"policy_key"})
        },
        indexes = {
                @Index(name = "idx_notif_policy_status_scope", columnList = "status, scope_type"),
                @Index(name = "idx_notif_policy_tenant", columnList = "tenant_id, status"),
                @Index(name = "idx_notif_policy_type", columnList = "target_notification_type, status"),
                @Index(name = "idx_notif_policy_purpose", columnList = "target_purpose, status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationPolicy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_key", nullable = false, unique = true, length = 100)
    private String policyKey;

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
    @Builder.Default
    private Integer precedence = 100;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private PolicyLifecycleStatus status = PolicyLifecycleStatus.DRAFT;

    @Column(name = "active_version_number")
    private Integer activeVersionNumber;

    @Column(name = "latest_version_number", nullable = false)
    @Builder.Default
    private Integer latestVersionNumber = 1;

    @Enumerated(EnumType.STRING)
    @Column(name = "action_outcome", nullable = false, length = 30)
    @Builder.Default
    private PolicyDecisionOutcome actionOutcome = PolicyDecisionOutcome.ALLOW;

    @Enumerated(EnumType.STRING)
    @Column(name = "assigned_priority", nullable = false, length = 20)
    @Builder.Default
    private NotificationPriority assignedPriority = NotificationPriority.NORMAL;

    @Enumerated(EnumType.STRING)
    @Column(name = "min_priority", length = 20)
    private NotificationPriority minPriority;

    @Enumerated(EnumType.STRING)
    @Column(name = "max_priority", length = 20)
    private NotificationPriority maxPriority;

    @Column(name = "allowed_channels_csv", nullable = false, length = 200)
    @Builder.Default
    private String allowedChannelsCsv = "IN_APP,EMAIL,WEBSOCKET";

    @Column(name = "eligible_recipient_categories_csv", nullable = false, length = 300)
    @Builder.Default
    private String eligibleRecipientCategoriesCsv = "ANY";

    @Column(name = "effective_from")
    private LocalDateTime effectiveFrom;

    @Column(name = "effective_until")
    private LocalDateTime effectiveUntil;

    @Column(name = "created_by", length = 120)
    private String createdBy;

    @Column(name = "updated_by", length = 120)
    private String updatedBy;

    @Column(name = "activated_by", length = 120)
    private String activatedBy;

    @Column(name = "activated_at")
    private LocalDateTime activatedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "lock_version", nullable = false)
    @Builder.Default
    private Long lockVersion = 0L;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.updatedAt == null) {
            this.updatedAt = now;
        }
        if (this.status == null) {
            this.status = PolicyLifecycleStatus.DRAFT;
        }
        if (this.precedence == null) {
            this.precedence = 100;
        }
        if (this.latestVersionNumber == null) {
            this.latestVersionNumber = 1;
        }
        if (this.actionOutcome == null) {
            this.actionOutcome = PolicyDecisionOutcome.ALLOW;
        }
        if (this.assignedPriority == null) {
            this.assignedPriority = NotificationPriority.NORMAL;
        }
        if (this.allowedChannelsCsv == null || this.allowedChannelsCsv.isBlank()) {
            this.allowedChannelsCsv = "IN_APP,EMAIL,WEBSOCKET";
        }
        if (this.eligibleRecipientCategoriesCsv == null || this.eligibleRecipientCategoriesCsv.isBlank()) {
            this.eligibleRecipientCategoriesCsv = "ANY";
        }
        if (this.lockVersion == null) {
            this.lockVersion = 0L;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

