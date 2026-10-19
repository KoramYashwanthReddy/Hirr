package com.hyrrapp.modules.billing.dto.analytics;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RevenueTrendPointDto {
    private String date;
    private String label;
    private String currency;
    private BigDecimal mrr;
    private BigDecimal arr;
    private BigDecimal netNewMrr;
    private BigDecimal newMrr;
    private BigDecimal expansionMrr;
    private BigDecimal contractionMrr;
    private BigDecimal churnedMrr;
    private long activeSubscriptions;
}
