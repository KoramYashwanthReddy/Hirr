package com.hyrrapp.modules.billing.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "billing_trial_history", uniqueConstraints = {
        @UniqueConstraint(name = "uq_trial_history_user", columnNames = {"user_id"}),
        @UniqueConstraint(name = "uq_trial_history_company", columnNames = {"company_id"})
}, indexes = {
        @Index(name = "idx_trial_hist_account", columnList = "billing_account_id"),
        @Index(name = "idx_trial_hist_user", columnList = "user_id"),
        @Index(name = "idx_trial_hist_company", columnList = "company_id"),
        @Index(name = "idx_trial_hist_status", columnList = "status"),
        @Index(name = "idx_trial_hist_end_date", columnList = "trial_end_date")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BillingTrialHistoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "billing_account_id")
    private Long billingAccountId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "subscription_id", nullable = false)
    private Long subscriptionId;

    @Column(name = "plan_id", nullable = false)
    private Long planId;

    @Column(name = "plan_version_id")
    private Long planVersionId;

    @Column(name = "trial_start_date", nullable = false)
    private LocalDateTime trialStartDate;

    @Column(name = "trial_end_date", nullable = false)
    private LocalDateTime trialEndDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private TrialStatus status = TrialStatus.ACTIVE;

    @Column(name = "converted_at")
    private LocalDateTime convertedAt;

    @Column(name = "converted_transaction_id", length = 100)
    private String convertedTransactionId;

    @Column(name = "expired_at")
    private LocalDateTime expiredAt;

    @Column(name = "canceled_at")
    private LocalDateTime canceledAt;

    @Column(name = "notes", length = 500)
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
