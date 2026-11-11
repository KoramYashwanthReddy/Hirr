package com.hyrrapp.modules.referral.ledger.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AccountBalanceSummaryDto {
    private Long companyId;
    private String accountCode;
    private String accountName;
    private String currency;
    private BigDecimal totalDebit;
    private BigDecimal totalCredit;
    private BigDecimal netBalance;
    private String normalBalanceDirection;
    private BigDecimal typedBalance;
}

