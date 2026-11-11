package com.hyrrapp.modules.referral.superadmin.financial.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MonetaryFundingSummaryDto {

    private String currency;
    private BigDecimal totalFundedBalance;
    private BigDecimal availableBalance;
    private BigDecimal reservedBalance;
    private int accountsCount;
}

