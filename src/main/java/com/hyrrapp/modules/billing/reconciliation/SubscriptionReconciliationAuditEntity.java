package com.hyrrapp.modules.billing.reconciliation;

import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "billing_subscription_reconciliation_audits",
        indexes = {
                @Index(name = "idx_sub_rec_audit_company", columnList = "company_id"),
                @Index(name = "idx_sub_rec_audit_sub", columnList = "subscription_id"),
                @Index(name = "idx_sub_rec_audit_time", columnList = "reconciled_at DESC"),
                @Index(name = "idx_sub_rec_audit_corr", columnList = "correlation_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionReconciliationAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "subscription_id", nullable = false)
    private Long subscriptionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", length = 32)
    private SubscriptionStatus previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "reconciled_status", nullable = false, length = 32)
    private SubscriptionStatus reconciledStatus;

    @Column(name = "discrepancy_type", length = 64)
    private String discrepancyType;

    @Column(name = "action_taken", nullable = false, length = 64)
    private String actionTaken;

    @Column(name = "discrepancy_details", columnDefinition = "TEXT")
    private String discrepancyDetails;

    @Column(name = "actor", nullable = false, length = 100)
    private String actor;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    @Column(name = "reconciled_at", nullable = false, updatable = false)
    private LocalDateTime reconciledAt;

    @PrePersist
    public void onPrePersist() {
        if (reconciledAt == null) {
            reconciledAt = LocalDateTime.now();
        }
    }
}

