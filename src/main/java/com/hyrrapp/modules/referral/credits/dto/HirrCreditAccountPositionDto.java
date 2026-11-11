package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditWalletStatus;
import com.hyrrapp.modules.referral.credits.enums.RewardUnitType;
import com.hyrrapp.modules.referral.credits.enums.WalletProvisioningSource;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HirrCreditAccountPositionDto {

    private Long id;
    private String accountReference;
    private HirrCreditAccountType accountType;
    private Long ownerUserId;
    private Long companyId;
    private String platformWalletCode;
    @Builder.Default
    private HirrCreditWalletStatus walletStatus = HirrCreditWalletStatus.ACTIVE;
    @Builder.Default
    private String walletPurpose = "GENERAL_CREDITS";
    @Builder.Default
    private WalletProvisioningSource provisioningSource = WalletProvisioningSource.ON_DEMAND;
    private Long provisionedByUserId;
    private String policyReference;
    private String statusReason;
    private LocalDateTime statusChangedAt;
    private Long statusChangedByUserId;
    private LocalDateTime closedAt;
    private RewardUnitType rewardUnitType;
    private BigDecimal pendingCredits;
    private BigDecimal availableCredits;
    private BigDecimal reservedCredits;
    private BigDecimal redeemedCredits;
    private BigDecimal expiredCredits;
    private BigDecimal reversedCredits;
    private BigDecimal unrecoveredRedeemedCredits;
    private boolean recoveryRestrictionActive;
    private boolean frozenForFraud;
    private boolean allowNegativeBalance;
    private String lastTransactionReference;
    private LocalDateTime lastActivityAt;
    private Long version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
