package com.hyrrapp.modules.referral.entity;

import com.hyrrapp.modules.referral.model.ReferralAuditEventCategory;
import com.hyrrapp.modules.referral.model.ReferralAuditEventType;
import com.hyrrapp.modules.referral.model.ReferralAuditOutcome;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Append-only, immutable JPA entity representing a referral audit event or administrative action record (Module 07).
 * Mapped to PostgreSQL table referral_audit_events (V167_1).
 */
@Entity
@Table(
        name = "referral_audit_events",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_ref_audit_event_uuid", columnNames = {"event_uuid"}),
                @UniqueConstraint(name = "uk_ref_audit_idempotency", columnNames = {"idempotency_key"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralAuditEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_uuid", nullable = false, updatable = false, length = 64)
    private String eventUuid;

    @Column(name = "idempotency_key", updatable = false, length = 128)
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, updatable = false, length = 64)
    private ReferralAuditEventType eventType;

    @Enumerated(EnumType.STRING)
    @Column(name = "action_category", nullable = false, updatable = false, length = 64)
    private ReferralAuditEventCategory actionCategory;

    @Column(name = "resource_type", nullable = false, updatable = false, length = 64)
    private String resourceType;

    @Column(name = "resource_id", updatable = false)
    private Long resourceId;

    @Column(name = "referral_id", updatable = false)
    private Long referralId;

    @Column(name = "campaign_id", updatable = false)
    private Long campaignId;

    @Column(name = "company_id", updatable = false)
    private Long companyId;

    @Column(name = "actor_user_id", updatable = false)
    private Long actorUserId;

    @Column(name = "actor_display_name", nullable = false, updatable = false, length = 150)
    private String actorDisplayName;

    @Column(name = "actor_email_masked", updatable = false, length = 150)
    private String actorEmailMasked;

    @Column(name = "actor_role", nullable = false, updatable = false, length = 64)
    private String actorRole;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome", nullable = false, updatable = false, length = 32)
    @Builder.Default
    private ReferralAuditOutcome outcome = ReferralAuditOutcome.SUCCESS;

    @Column(name = "change_summary", nullable = false, updatable = false, length = 500)
    private String changeSummary;

    @Column(name = "previous_state_snapshot", columnDefinition = "TEXT", updatable = false)
    private String previousStateSnapshot;

    @Column(name = "resulting_state_snapshot", columnDefinition = "TEXT", updatable = false)
    private String resultingStateSnapshot;

    @Column(name = "admin_reason", updatable = false, length = 500)
    private String adminReason;

    @Column(name = "correlation_id", nullable = false, updatable = false, length = 64)
    private String correlationId;

    @Column(name = "source_channel", nullable = false, updatable = false, length = 64)
    @Builder.Default
    private String sourceChannel = "WEB_API";

    @Column(name = "reward_id", updatable = false)
    private Long rewardId;

    @Column(name = "ledger_transaction_reference", updatable = false, length = 128)
    private String ledgerTransactionReference;

    @Column(name = "dispute_id", updatable = false)
    private Long disputeId;

    @Column(name = "approval_request_reference", updatable = false, length = 64)
    private String approvalRequestReference;

    @Column(name = "ip_address", updatable = false, length = 64)
    private String ipAddress;

    @Column(name = "user_agent", updatable = false, length = 255)
    private String userAgent;

    @Column(name = "metadata_json", columnDefinition = "TEXT", updatable = false)
    private String metadataJson;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private LocalDateTime occurredAt;

    @PrePersist
    protected void onCreate() {
        if (this.eventUuid == null || this.eventUuid.isBlank()) {
            this.eventUuid = "rae-" + UUID.randomUUID();
        }
        if (this.occurredAt == null) {
            this.occurredAt = LocalDateTime.now();
        }
        if (this.outcome == null) {
            this.outcome = ReferralAuditOutcome.SUCCESS;
        }
        if (this.sourceChannel == null || this.sourceChannel.isBlank()) {
            this.sourceChannel = "WEB_API";
        }
        if (this.eventType != null && this.actionCategory == null) {
            this.actionCategory = this.eventType.getCategory();
        }
        if (this.eventType != null && (this.resourceType == null || this.resourceType.isBlank())) {
            this.resourceType = this.eventType.getDefaultResourceType();
        }
    }

    @PreUpdate
    public void onUpdate() {
        throw new UnsupportedOperationException("Referral audit records are append-only and immutable: UPDATE is prohibited.");
    }

    @PreRemove
    public void onRemove() {
        throw new UnsupportedOperationException("Referral audit records are append-only and immutable: DELETE is prohibited.");
    }
}

