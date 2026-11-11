package com.hyrrapp.modules.referral.currency.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NormalizeAmountResponse {

    private BigDecimal originalAmount;
    private BigDecimal normalizedAmount;
    private String currency;
    private Integer precision;
    private RoundingMode roundingMode;
    private String formatted;
}

