package com.hyrrapp.modules.billing.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "billing_addon_purchases", indexes = {
        @Index(name = "idx_addon_purch_account", columnList = "account_id, audience")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AddonPurchaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "account_id", nullable = false)
    private Long accountId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PlanAudience audience;

    @Column(name = "addon_id", nullable = false)
    private Long addonId;

    @Column(name = "addon_code", nullable = false, length = 100)
    private String addonCode;

    @Column(name = "total_credits", nullable = false)
    private Integer totalCredits;

    @Column(name = "remaining_credits", nullable = false)
    private Integer remainingCredits;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "billing_account_id")
    private Long billingAccountId;

    @Column(name = "subscription_id")
    private Long subscriptionId;

    @Column(name = "purchased_quantity")
    @Builder.Default
    private Integer purchasedQuantity = 1;

    @Column(name = "redemption_reference", length = 64)
    private String redemptionReference;

    @Column(name = "provisioned_entitlement_id")
    private Long provisionedEntitlementId;

    @Column(name = "purchase_status", length = 32)
    @Builder.Default
    private String purchaseStatus = "ACTIVE";

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.purchasedQuantity == null) {
            this.purchasedQuantity = 1;
        }
        if (this.purchaseStatus == null) {
            this.purchaseStatus = "ACTIVE";
        }
    }
}
