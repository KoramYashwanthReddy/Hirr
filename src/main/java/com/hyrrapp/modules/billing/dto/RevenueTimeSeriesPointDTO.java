package com.hyrrapp.modules.billing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RevenueTimeSeriesPointDTO {
    private String label;          // e.g. "2026-10-01" or "Oct 2026"
    private String date;           // ISO date string "YYYY-MM-DD"
    private BigDecimal grossRevenue;
    private BigDecimal refunds;
    private BigDecimal netRevenue;
    private long newSubscriptions;
    private long cancellations;
}
