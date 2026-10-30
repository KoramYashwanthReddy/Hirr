package com.hyrrapp.modules.recruitment.compensation.dto;

import com.hyrrapp.modules.recruitment.compensation.enums.CompensationPayPeriod;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NormalizedCompensationDto {

    private CompensationPayPeriod payPeriod;
    private BigDecimal annualBaseMin;
    private BigDecimal annualBaseMax;
    private BigDecimal monthlyEquivalentMin;
    private BigDecimal monthlyEquivalentMax;
    private BigDecimal guaranteedAnnualCashMin;
    private BigDecimal guaranteedAnnualCashMax;
    private BigDecimal firstYearEstimatedCashMin;
    private BigDecimal firstYearEstimatedCashMax;
    private boolean isNormalized;
    private String normalizationBasis;

    @Builder.Default
    private List<String> assumptions = new ArrayList<>();
}

