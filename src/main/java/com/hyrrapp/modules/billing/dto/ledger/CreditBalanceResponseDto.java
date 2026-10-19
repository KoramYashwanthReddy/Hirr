package com.hyrrapp.modules.billing.dto.ledger;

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
public class CreditBalanceResponseDto {

    private Long billingAccountId;
    private String currency;
    private BigDecimal availableBalance;
    private BigDecimal pendingBalance;
    private BigDecimal lifetimeGranted;
    private BigDecimal lifetimeConsumed;
    private BigDecimal lifetimeRefunded;
    private String lastEntryReference;
    private LocalDateTime updatedAt;
}
