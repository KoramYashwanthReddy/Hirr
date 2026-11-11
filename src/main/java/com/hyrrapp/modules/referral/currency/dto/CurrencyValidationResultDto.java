package com.hyrrapp.modules.referral.currency.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CurrencyValidationResultDto {

    private boolean valid;
    private String currency;
    private Integer minorUnitPrecision;
    private boolean isOperational;
    private BigDecimal originalAmount;
    private BigDecimal normalizedAmount;
    private String formattedSample;
    private String message;
}

