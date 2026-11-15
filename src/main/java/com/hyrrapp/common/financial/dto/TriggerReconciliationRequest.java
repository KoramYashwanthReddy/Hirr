package com.hyrrapp.common.financial.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TriggerReconciliationRequest {

    @Builder.Default
    private String provider = "RAZORPAY";

    private Instant periodStart;

    private Instant periodEnd;

    private List<ProviderTransactionItem> providerItems;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProviderTransactionItem {
        private String providerTransactionId;
        private String transactionReference;
        private BigDecimal amount;
        private String currency;
        private String status;
    }
}

