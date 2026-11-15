package com.hyrrapp.modules.support.billing.dto;

import lombok.*;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BillingCaseStatsDto {
    private long totalCases;
    private long openCases;
    private long investigatingCases;
    private long awaitingCustomerCases;
    private long awaitingProviderCases;
    private long awaitingFinancialActionCases;
    private long escalatedCases;
    private long resolvedCases;
    private long reopenedCases;
    private long unassignedCases;
    private long pendingRefundInquiries;
    private Map<String, Long> statusDistribution;
    private Map<String, Long> categoryDistribution;
}

