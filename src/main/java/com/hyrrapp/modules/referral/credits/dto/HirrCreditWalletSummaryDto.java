package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditWalletStatus;
import com.hyrrapp.modules.referral.credits.enums.RewardUnitType;
import com.hyrrapp.modules.referral.credits.enums.WalletProvisioningSource;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Authoritative Hirr Credits Wallet Summary DTO (Module 60 Section 8.3).
 * Exposes verified credit quantities and wallet ownership/lifecycle metadata
 * without mixing monetary accounting balances.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HirrCreditWalletSummaryDto {

    private Long walletId;
    private String walletReference;
    private HirrCreditAccountType ownerType;
    private Long ownerUserId;
    private Long companyId;
    private String platformWalletCode;
    private HirrCreditWalletStatus walletStatus;
    private String walletPurpose;
    private WalletProvisioningSource provisioningSource;
    private Long provisionedByUserId;
    private String policyReference;
    private String statusReason;
    private LocalDateTime statusChangedAt;
    private Long statusChangedByUserId;
    private LocalDateTime closedAt;

    @Builder.Default
    private RewardUnitType rewardUnitType = RewardUnitType.HIRR_CREDITS;

    private BigDecimal availableCredits;
    private BigDecimal pendingCredits;
    private BigDecimal reservedCredits;
    private BigDecimal redeemedCredits;
    private BigDecimal expiredCredits;
    private BigDecimal reversedCredits;
    private BigDecimal unrecoveredRedeemedCredits;

    private boolean recoveryRestrictionActive;
    private boolean frozenForFraud;
    private boolean allowNegativeBalance;
    private boolean eligibleForCreditOperations;
    private boolean idempotentReplay;

    private String lastTransactionReference;
    private LocalDateTime lastActivityAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

