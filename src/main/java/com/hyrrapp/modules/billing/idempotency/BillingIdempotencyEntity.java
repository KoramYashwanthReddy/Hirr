package com.hyrrapp.modules.billing.idempotency;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Durable record of an idempotent billing or financial operation in PostgreSQL.
 * Guarantees that duplicate requests, network retries, and concurrent submissions
 * resolve to the same logical operation with no duplicated financial side-effects.
 */
@Entity
@Table(name = "billing_idempotency_records",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_billing_idempotency_scope_key", columnNames = {"scope", "idempotency_key"})
        },
        indexes = {
                @Index(name = "idx_idem_scope_key", columnList = "scope, idempotency_key"),
                @Index(name = "idx_idem_status_expires", columnList = "status, expires_at"),
                @Index(name = "idx_idem_resource_id", columnList = "resource_id"),
                @Index(name = "idx_idem_account_id", columnList = "billing_account_id"),
                @Index(name = "idx_idem_created_at", columnList = "created_at DESC")
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BillingIdempotencyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "scope", nullable = false, length = 128)
    private String scope;

    @Column(name = "billing_account_id")
    private Long billingAccountId;

    @Enumerated(EnumType.STRING)
    @Column(name = "operation_type", nullable = false, length = 64)
    private IdempotencyOperationType operationType;

    @Column(name = "request_fingerprint", nullable = false, length = 64)
    private String requestFingerprint;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private IdempotencyRecordStatus status = IdempotencyRecordStatus.PENDING;

    @Column(name = "resource_id", length = 128)
    private String resourceId;

    @Column(name = "response_payload", columnDefinition = "TEXT")
    private String responsePayload;

    @Column(name = "error_category", length = 64)
    private String errorCategory;

    @Column(name = "error_message", length = 500)
    private String errorMessage;

    @Column(name = "owner_worker_id", length = 128)
    private String ownerWorkerId;

    @Column(name = "fencing_token", nullable = false)
    @Builder.Default
    private Long fencingToken = 1L;

    @Column(name = "last_heartbeat_at")
    private LocalDateTime lastHeartbeatAt;

    @Column(name = "provider_operation_ref", length = 150)
    private String providerOperationRef;

    @Column(name = "reconciliation_notes", columnDefinition = "TEXT")
    private String reconciliationNotes;

    @Column(name = "attempt_count", nullable = false)
    @Builder.Default
    private Integer attemptCount = 1;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.updatedAt == null) {
            this.updatedAt = now;
        }
        if (this.expiresAt == null) {
            // Default 24 hours expiry for completed/pending records
            this.expiresAt = now.plusHours(24);
        }
        if (this.fencingToken == null) {
            this.fencingToken = 1L;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public boolean isTerminal() {
        return status == IdempotencyRecordStatus.SUCCEEDED 
                || status == IdempotencyRecordStatus.FAILED_FINAL 
                || status == IdempotencyRecordStatus.CANCELLED;
    }

    public boolean isProcessing() {
        return status == IdempotencyRecordStatus.IN_PROGRESS 
                || status == IdempotencyRecordStatus.PENDING 
                || status == IdempotencyRecordStatus.RECEIVED;
    }

    public boolean isExpired() {
        return expiresAt != null && LocalDateTime.now().isAfter(expiresAt);
    }
}
