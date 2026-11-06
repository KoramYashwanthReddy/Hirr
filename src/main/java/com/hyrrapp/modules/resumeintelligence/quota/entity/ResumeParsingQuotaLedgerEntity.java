package com.hyrrapp.modules.resumeintelligence.quota.entity;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "resume_parsing_quota_ledgers", uniqueConstraints = {
        @UniqueConstraint(name = "uq_resume_parsing_ledger_period", columnNames = {"user_id", "period_start", "period_end"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResumeParsingQuotaLedgerEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "billing_account_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private BillingAccountEntity billingAccount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "subscription_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private SubscriptionEntity subscription;

    @Column(name = "plan_code", nullable = false, length = 100)
    @Builder.Default
    private String planCode = "FREE";

    @Column(name = "period_start", nullable = false)
    private LocalDateTime periodStart;

    @Column(name = "period_end", nullable = false)
    private LocalDateTime periodEnd;

    @Column(name = "allocated_quota", nullable = false)
    @Builder.Default
    private int allocatedQuota = 1; // -1 for unlimited

    @Column(name = "consumed_count", nullable = false)
    @Builder.Default
    private int consumedCount = 0;

    @Column(name = "reserved_count", nullable = false)
    @Builder.Default
    private int reservedCount = 0;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "ledger", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<ResumeParsingUsageOperationEntity> operations = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public boolean isUnlimited() {
        return allocatedQuota == -1;
    }

    public int getAvailableQuota() {
        if (isUnlimited()) {
            return Integer.MAX_VALUE;
        }
        return Math.max(0, allocatedQuota - (consumedCount + reservedCount));
    }

    public boolean hasAvailableQuota() {
        return isUnlimited() || getAvailableQuota() > 0;
    }
}

