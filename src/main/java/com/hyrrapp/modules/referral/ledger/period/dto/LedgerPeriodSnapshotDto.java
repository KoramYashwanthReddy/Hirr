package com.hyrrapp.modules.referral.ledger.period.dto;

import com.hyrrapp.modules.referral.ledger.period.enums.LedgerSnapshotStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LedgerPeriodSnapshotDto {

    private Long id;
    private String snapshotReference;
    private Long financialPeriodId;
    private String periodReference;
    private Long companyId;
    private String currency;
    private Integer snapshotVersion;
    private LedgerSnapshotStatus status;
    private LocalDateTime periodStart;
    private LocalDateTime periodEnd;
    private BigDecimal openingTotalDebit;
    private BigDecimal openingTotalCredit;
    private BigDecimal periodTotalDebit;
    private BigDecimal periodTotalCredit;
    private BigDecimal closingTotalDebit;
    private BigDecimal closingTotalCredit;
    private Integer journalCount;
    private Integer entryCount;
    private BigDecimal activeEscrowBalance;
    private BigDecimal pendingPayableBalance;
    private BigDecimal compensatedAmountTotal;
    private Long reconciliationRunId;
    private String integrityHash;
    private Long createdByUserId;
    private LocalDateTime finalizedAt;
    @Builder.Default
    private List<AccountBalanceSnapshotLineDto> accountBalances = new ArrayList<>();
}

