package com.hyrrapp.notification.decision;

import com.hyrrapp.notification.entity.NotificationPriority;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Module 32: Immutable Decision Audit Entity.
 * Preserves structured decision evidence from the notification decision engine (Module 31),
 * including relevance outcomes, assigned priority, channel selection, exclusions, reason codes,
 * and correlation metadata.
 */
@Entity
@Table(
        name = "notification_decision_audits",
        indexes = {
                @Index(name = "idx_notif_dec_audit_tenant_outcome", columnList = "tenant_id, outcome"),
                @Index(name = "idx_notif_dec_audit_user", columnList = "user_id"),
                @Index(name = "idx_notif_dec_audit_notification", columnList = "notification_id"),
                @Index(name = "idx_notif_dec_audit_evaluated_at", columnList = "evaluated_at"),
                @Index(name = "idx_notif_dec_audit_decision_id", columnList = "decision_id", unique = true)
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationDecisionAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "decision_id", nullable = false, length = 80, unique = true)
    private String decisionId;

    @Column(name = "notification_id")
    private Long notificationId;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "event_type", length = 80)
    private String eventType;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome", nullable = false, length = 40)
    private NotificationDecisionOutcome outcome;

    @Enumerated(EnumType.STRING)
    @Column(name = "effective_priority", nullable = false, length = 20)
    private NotificationPriority effectivePriority;

    @Column(name = "selected_channels", length = 255)
    private String selectedChannels;

    @Column(name = "suppressed_channels", length = 2000)
    private String suppressedChannels;

    @Column(name = "deferred_channels", length = 1000)
    private String deferredChannels;

    @Column(name = "reason_codes", length = 1000)
    private String reasonCodes;

    @Enumerated(EnumType.STRING)
    @Column(name = "primary_reason_code", length = 60)
    private NotificationDecisionReasonCode primaryReasonCode;

    @Column(name = "explanation", length = 2000)
    private String explanation;

    @Column(name = "matched_policy_key", length = 100)
    private String matchedPolicyKey;

    @Column(name = "matched_policy_version")
    private Integer matchedPolicyVersion;

    @Column(name = "correlation_id", length = 120)
    private String correlationId;

    @Column(name = "idempotency_key", length = 255)
    private String idempotencyKey;

    @Column(name = "fallback_applied")
    @Builder.Default
    private boolean fallbackApplied = false;

    @Column(name = "dry_run")
    @Builder.Default
    private boolean dryRun = false;

    @Column(name = "evaluated_at", nullable = false, updatable = false)
    private LocalDateTime evaluatedAt;

    @PrePersist
    protected void onCreate() {
        if (this.evaluatedAt == null) {
            this.evaluatedAt = LocalDateTime.now();
        }
    }
}

