package com.hyrrapp.modules.billing.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "billing_audit_logs", indexes = {
        @Index(name = "idx_billing_audit_created", columnList = "created_at DESC"),
        @Index(name = "idx_billing_audit_action", columnList = "action"),
        @Index(name = "idx_billing_audit_account", columnList = "billing_account_id, created_at DESC"),
        @Index(name = "idx_billing_audit_category", columnList = "event_category, created_at DESC"),
        @Index(name = "idx_billing_audit_target", columnList = "target_entity, target_entity_id"),
        @Index(name = "idx_billing_audit_correlation", columnList = "correlation_id"),
        @Index(name = "idx_billing_audit_chain", columnList = "chain_partition_key, chain_sequence"),
        @Index(name = "idx_billing_audit_actor", columnList = "actor_email, created_at DESC")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BillingAuditLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", length = 100, unique = true)
    private String eventId;

    @Column(name = "actor_id")
    private Long actorId;

    @Column(name = "actor_email", nullable = false, length = 100)
    private String actorEmail;

    @Column(name = "actor_role", length = 50)
    private String actorRole;

    @Column(name = "actor_type", length = 50)
    @Builder.Default
    private String actorType = "USER";

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "billing_account_id")
    private Long billingAccountId;

    @Column(name = "organization_id")
    private Long organizationId;

    @Column(name = "event_category", length = 50)
    @Builder.Default
    private String eventCategory = "BILLING";

    @Column(nullable = false, length = 100)
    private String action;

    @Column(name = "target_entity", length = 100)
    private String targetEntity;

    @Column(name = "target_entity_id", length = 100)
    private String targetEntityId;

    @Column(name = "safe_summary", length = 500)
    private String safeSummary;

    @Column(length = 500)
    private String reason;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @Column(length = 30)
    @Builder.Default
    private String outcome = "SUCCESS";

    @Column(length = 30)
    @Builder.Default
    private String severity = "INFO";

    @Column(name = "correlation_id", length = 100)
    private String requestCorrelationId;

    @Column(name = "causation_id", length = 100)
    private String causationId;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "diff_json", columnDefinition = "TEXT")
    private String diffJson;

    @Column(name = "metadata_json", columnDefinition = "TEXT")
    private String metadataJson;

    @Column(name = "integrity_hash", length = 64)
    private String integrityHash;

    @Column(name = "previous_record_hash", length = 64)
    private String previousRecordHash;

    @Column(name = "chain_partition_key", length = 64)
    @Builder.Default
    private String chainPartitionKey = "GLOBAL";

    @Column(name = "chain_sequence")
    @Builder.Default
    private Long chainSequence = 1L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.eventId == null) {
            this.eventId = "SEC-AUD-" + System.currentTimeMillis() + "-" + java.util.UUID.randomUUID().toString().substring(0, 8);
        }
        if (this.chainPartitionKey == null) {
            this.chainPartitionKey = "GLOBAL";
        }
    }

    @PreUpdate
    public void onPreUpdate() {
        throw new UnsupportedOperationException("Billing audit log entries are immutable and cannot be updated.");
    }

    @PreRemove
    public void onPreRemove() {
        throw new UnsupportedOperationException("Billing audit log entries are immutable and cannot be deleted.");
    }
}
