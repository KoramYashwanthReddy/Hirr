package com.hyrrapp.modules.billing.dto.ledger;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApplyCreditResultDto {

    private boolean success;
    private Long billingAccountId;
    private String currency;
    private BigDecimal amountApplied;
    private BigDecimal remainingPayable;
    private BigDecimal balanceAfter;
    private String ledgerEntryReference;
    private String message;
}
