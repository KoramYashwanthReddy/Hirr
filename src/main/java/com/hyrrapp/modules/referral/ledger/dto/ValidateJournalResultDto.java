package com.hyrrapp.modules.referral.ledger.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ValidateJournalResultDto {
    private boolean valid;
    private List<String> errors;
    private BigDecimal totalDebitAmount;
    private BigDecimal totalCreditAmount;
    private String currency;
    private int entryCount;
}

