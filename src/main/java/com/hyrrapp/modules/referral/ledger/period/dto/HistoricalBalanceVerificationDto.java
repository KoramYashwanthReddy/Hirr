package com.hyrrapp.modules.referral.ledger.period.dto;

import com.hyrrapp.modules.referral.ledger.period.enums.HistoricalVerificationOutcome;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HistoricalBalanceVerificationDto {

    private Long id;
    private String verificationReference;
    private Long financialPeriodId;
    private String periodReference;
    private Long periodSnapshotId;
    private String snapshotReference;
    private Long companyId;
    private String currency;
    private HistoricalVerificationOutcome outcome;
    private BigDecimal recalculatedOpeningDebit;
    private BigDecimal recalculatedOpeningCredit;
    private BigDecimal recalculatedPeriodDebit;
    private BigDecimal recalculatedPeriodCredit;
    private BigDecimal recalculatedClosingDebit;
    private BigDecimal recalculatedClosingCredit;
    private Integer recalculatedJournalCount;
    private Integer recalculatedEntryCount;
    private String recalculatedIntegrityHash;
    private Boolean hashMatches;
    private Boolean balancesMatch;
    private Integer accountsVerified;
    private Integer accountsMismatched;
    private String discrepancyDetails;
    private Long verifiedByUserId;
    private LocalDateTime verifiedAt;
}

