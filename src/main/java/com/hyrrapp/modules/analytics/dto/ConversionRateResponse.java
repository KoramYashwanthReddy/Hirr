package com.hyrrapp.modules.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConversionRateResponse {
    private BigDecimal appliedToInterviewRate;
    private BigDecimal interviewToOfferRate;
    private BigDecimal appliedToOfferRate;
    private BigDecimal interviewToRejectionRate;
}
