package com.hyrrapp.notification.subscription;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Module 29: Local Notification-Side Subscription-Derived Eligibility Projection Entity.
 * Maintains a local, bounded projection of company subscription status and feature entitlements
 * to support low-latency eligibility decisions without creating a second authoritative billing database.
 */
@Entity
@Table(
        name = "notification_subscription_projections",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_notif_sub_proj_company", columnNames = {"company_id"})
        },
        indexes = {
                @Index(name = "idx_notif_sub_proj_status", columnList = "status"),
                @Index(name = "idx_notif_sub_proj_reconciled", columnList = "last_reconciled_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanySubscriptionProjection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "subscription_id")
    private Long subscriptionId;

    @Column(name = "company_id", nullable = false, unique = true)
    private Long companyId;

    @Column(name = "plan_code", nullable = false, length = 64)
    private String planCode;

    @Column(name = "plan_version")
    @Builder.Default
    private Integer planVersion = 1;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "subscription_active", nullable = false)
    @Builder.Default
    private boolean subscriptionActive = true;

    @Column(name = "current_period_start")
    private LocalDateTime currentPeriodStart;

    @Column(name = "current_period_end")
    private LocalDateTime currentPeriodEnd;

    @Column(name = "cancel_effective_at")
    private LocalDateTime cancelEffectiveAt;

    @Column(name = "entitled_features", columnDefinition = "TEXT")
    private String entitledFeatures;

    @Column(name = "last_applied_event_id", length = 255)
    private String lastAppliedEventId;

    @Column(name = "last_applied_event_timestamp")
    private LocalDateTime lastAppliedEventTimestamp;

    @Column(name = "last_applied_version", nullable = false)
    @Builder.Default
    private Long lastAppliedVersion = 1L;

    @Column(name = "last_reconciled_at")
    private LocalDateTime lastReconciledAt;

    @Column(name = "reconciliation_status", nullable = false, length = 32)
    @Builder.Default
    private String reconciliationStatus = "IN_SYNC";

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @PreUpdate
    public void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public Set<String> parseEntitledFeatures() {
        if (entitledFeatures == null || entitledFeatures.isBlank()) {
            return Collections.emptySet();
        }
        return Arrays.stream(entitledFeatures.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toSet());
    }

    public boolean hasEntitlement(String entitlementId) {
        if (entitlementId == null || entitlementId.isBlank()) {
            return true;
        }
        if (!subscriptionActive || !"ACTIVE".equalsIgnoreCase(status)) {
            return false;
        }
        return parseEntitledFeatures().contains(entitlementId.trim());
    }
}

