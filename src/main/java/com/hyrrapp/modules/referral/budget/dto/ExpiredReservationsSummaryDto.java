package com.hyrrapp.modules.referral.budget.dto;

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
public class ExpiredReservationsSummaryDto {
    private int expiredCount;
    private BigDecimal totalAmountReleased;
    private String currency;
    private List<String> expiredReservationReferences;
}

