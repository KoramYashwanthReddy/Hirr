package com.hyrrapp.modules.referral.ledger.period.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AccountBalanceSnapshotLineDto {

    private Long id;
    private String accountCode;
    private String accountName;
    private String accountType;
    private String currency;
    private BigDecimal openingDebit;
    private BigDecimal openingCredit;
    private BigDecimal openingNetBalance;
    private BigDecimal periodDebit;
    private BigDecimal periodCredit;
    private BigDecimal periodNetChange;
    private BigDecimal closingDebit;
    private BigDecimal closingCredit;
    private BigDecimal closingNetBalance;
    private Integer entryCount;
}

