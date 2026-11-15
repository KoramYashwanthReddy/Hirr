package com.hyrrapp.modules.support.billing.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "support_case_verification_checks", indexes = {
        @Index(name = "idx_scvc_verification_id", columnList = "verification_id"),
        @Index(name = "idx_scvc_check_type", columnList = "check_type"),
        @Index(name = "idx_scvc_check_result", columnList = "check_result")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportCaseVerificationCheckEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "verification_id", nullable = false)
    private Long verificationId;

    @Column(name = "check_type", nullable = false, length = 64)
    private String checkType; // TRANSACTION_STATUS_CHECK, REFUND_EXECUTION_CHECK, INVOICE_SETTLEMENT_CHECK, SUBSCRIPTION_HEALTH_CHECK, DISCREPANCY_REMEDIATION_CHECK

    @Column(name = "expected_condition", nullable = false, columnDefinition = "TEXT")
    private String expectedCondition;

    @Column(name = "observed_condition", nullable = false, columnDefinition = "TEXT")
    private String observedCondition;

    @Column(name = "check_result", nullable = false, length = 32)
    private String checkResult; // PASS, FAIL, INCONCLUSIVE, SKIPPED

    @Column(name = "source_reference", length = 100)
    private String sourceReference;

    @Column(columnDefinition = "TEXT")
    private String details;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
