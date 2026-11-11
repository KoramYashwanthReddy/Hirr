package com.hyrrapp.modules.referral.ledger.reconciliation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TrialBalanceAccountLineDto {

    private String accountCode;
    private String accountName;
    private String accountType;
    private String currency;
    private BigDecimal totalDebit;
    private BigDecimal totalCredit;
    private BigDecimal netBalance;
    private boolean isNormalBalance;
}

