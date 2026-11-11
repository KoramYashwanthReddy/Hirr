package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditWalletStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HirrCreditLedgerSummaryDto {

    private String walletReference;
    private Long accountPositionId;
    private HirrCreditAccountType accountType;
    private Long ownerUserId;
    private Long companyId;
    private HirrCreditWalletStatus walletStatus;

    private BigDecimal availableCredits;
    private BigDecimal pendingCredits;
    private BigDecimal reservedCredits;
    private BigDecimal redeemedCredits;
    private BigDecimal expiredCredits;
    private BigDecimal reversedCredits;
    private BigDecimal unrecoveredRedeemedCredits;

    private BigDecimal totalPostedBalance;
    private BigDecimal totalActiveBalance;
    private long totalTransactionsCount;

    private String lastTransactionReference;
    private LocalDateTime lastActivityAt;
}

