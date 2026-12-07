package com.hyrrapp.modules.billing.dunning;

import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Audit and execution record of an individual payment recovery attempt.
 */
@Entity
@Table(name = "billing_payment_recovery_attempts", uniqueConstraints = {
        @UniqueConstraint(name = "uk_recovery_attempt_case_number", columnNames = {"recovery_case_id", "attempt_number"})
}, indexes = {
        @Index(name = "idx_recovery_att_case_id", columnList = "recovery_case_id"),
        @Index(name = "idx_recovery_att_status", columnList = "status")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentRecoveryAttemptEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "recovery_case_id", nullable = false)
    private Long recoveryCaseId;

    @Column(name = "attempt_number", nullable = false)
    private int attemptNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "attempt_type", nullable = false, length = 32)
    private RecoveryAttemptType attemptType;

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 128)
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider", length = 32)
    private PaymentProviderType provider;

    @Column(name = "provider_payment_id", length = 128)
    private String providerPaymentId;

    @Column(nullable = false, length = 32)
    private String status; // SUCCESS, DECLINED, UNKNOWN, ACTION_REQUIRED, FAILED

    @Enumerated(EnumType.STRING)
    @Column(name = "failure_category", length = 64)
    private PaymentFailureCategory failureCategory;

    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    @Column(name = "executed_at", nullable = false)
    @Builder.Default
    private LocalDateTime executedAt = LocalDateTime.now();

    @Column(name = "duration_ms")
    private Long durationMs;

    @Column(length = 128)
    private String actor;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (executedAt == null) executedAt = LocalDateTime.now();
    }
}
