package com.hyrrapp.modules.billing.dto.invoice;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceMetricsDto {
    private long totalInvoices;
    private long paidInvoices;
    private long pendingInvoices;
    private long overdueInvoices;
    private long voidedInvoices;
    private long failedGenerationInvoices;

    private BigDecimal totalInvoicedAmount;
    private BigDecimal totalCollectedAmount;
    private BigDecimal outstandingAmount;
    private BigDecimal totalRefundedAmount;

    private String formattedTotalInvoiced;
    private String formattedTotalCollected;
    private String formattedOutstanding;
    private String formattedTotalRefunded;
}
