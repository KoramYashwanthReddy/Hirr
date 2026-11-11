package com.hyrrapp.modules.referral.credits.entity;

import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditWalletStatus;
import com.hyrrapp.modules.referral.credits.enums.RewardUnitType;
import com.hyrrapp.modules.referral.credits.enums.WalletProvisioningSource;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "hirr_credit_account_positions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_hirr_cred_acct_pos_ref", columnNames = {"account_reference"}),
                @UniqueConstraint(name = "uk_hirr_cred_acct_pos_indiv", columnNames = {"account_type", "owner_user_id"}),
                @UniqueConstraint(name = "uk_hirr_cred_acct_pos_comp", columnNames = {"account_type", "company_id"}),
                @UniqueConstraint(name = "uk_hirr_cred_acct_pos_plat", columnNames = {"account_type", "platform_wallet_code"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HirrCreditAccountPositionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "account_reference", nullable = false, length = 64)
    private String accountReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, length = 48)
    @Builder.Default
    private HirrCreditAccountType accountType = HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT;

    @Column(name = "owner_user_id")
    private Long ownerUserId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "platform_wallet_code", length = 64)
    private String platformWalletCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "wallet_status", nullable = false, length = 32)
    @Builder.Default
    private HirrCreditWalletStatus walletStatus = HirrCreditWalletStatus.ACTIVE;

    @Column(name = "wallet_purpose", nullable = false, length = 64)
    @Builder.Default
    private String walletPurpose = "GENERAL_CREDITS";

    @Enumerated(EnumType.STRING)
    @Column(name = "provisioning_source", nullable = false, length = 64)
    @Builder.Default
    private WalletProvisioningSource provisioningSource = WalletProvisioningSource.ON_DEMAND;

    @Column(name = "provisioned_by_user_id")
    private Long provisionedByUserId;

    @Column(name = "policy_reference", length = 64)
    private String policyReference;

    @Column(name = "status_reason", columnDefinition = "TEXT")
    private String statusReason;

    @Column(name = "status_changed_at")
    private LocalDateTime statusChangedAt;

    @Column(name = "status_changed_by_user_id")
    private Long statusChangedByUserId;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "reward_unit_type", nullable = false, length = 32)
    @Builder.Default
    private RewardUnitType rewardUnitType = RewardUnitType.HIRR_CREDITS;

    @Column(name = "pending_credits", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal pendingCredits = BigDecimal.ZERO;

    @Column(name = "available_credits", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal availableCredits = BigDecimal.ZERO;

    @Column(name = "reserved_credits", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal reservedCredits = BigDecimal.ZERO;

    @Column(name = "redeemed_credits", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal redeemedCredits = BigDecimal.ZERO;

    @Column(name = "expired_credits", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal expiredCredits = BigDecimal.ZERO;

    @Column(name = "reversed_credits", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal reversedCredits = BigDecimal.ZERO;

    @Column(name = "unrecovered_redeemed_credits", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal unrecoveredRedeemedCredits = BigDecimal.ZERO;

    @Column(name = "recovery_restriction_active", nullable = false)
    @Builder.Default
    private Boolean recoveryRestrictionActive = false;

    @Column(name = "frozen_for_fraud", nullable = false)
    @Builder.Default
    private Boolean frozenForFraud = false;

    @Column(name = "allow_negative_balance", nullable = false)
    @Builder.Default
    private Boolean allowNegativeBalance = false;

    @Column(name = "last_transaction_reference", length = 64)
    private String lastTransactionReference;

    @Column(name = "last_activity_at")
    private LocalDateTime lastActivityAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onPrePersist() {
        if (this.accountType == null) {
            this.accountType = HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT;
        }
        if (this.walletStatus == null) {
            this.walletStatus = HirrCreditWalletStatus.ACTIVE;
        }
        if (this.walletPurpose == null || this.walletPurpose.isBlank()) {
            this.walletPurpose = "GENERAL_CREDITS";
        }
        if (this.provisioningSource == null) {
            this.provisioningSource = WalletProvisioningSource.ON_DEMAND;
        }
        if (this.rewardUnitType == null) {
            this.rewardUnitType = RewardUnitType.HIRR_CREDITS;
        }
        if (this.pendingCredits == null) {
            this.pendingCredits = BigDecimal.ZERO;
        }
        if (this.availableCredits == null) {
            this.availableCredits = BigDecimal.ZERO;
        }
        if (this.reservedCredits == null) {
            this.reservedCredits = BigDecimal.ZERO;
        }
        if (this.redeemedCredits == null) {
            this.redeemedCredits = BigDecimal.ZERO;
        }
        if (this.expiredCredits == null) {
            this.expiredCredits = BigDecimal.ZERO;
        }
        if (this.reversedCredits == null) {
            this.reversedCredits = BigDecimal.ZERO;
        }
        if (this.unrecoveredRedeemedCredits == null) {
            this.unrecoveredRedeemedCredits = BigDecimal.ZERO;
        }
        if (this.recoveryRestrictionActive == null) {
            this.recoveryRestrictionActive = false;
        }
        if (this.frozenForFraud == null) {
            this.frozenForFraud = false;
        }
        if (this.allowNegativeBalance == null) {
            this.allowNegativeBalance = false;
        }
    }
}
