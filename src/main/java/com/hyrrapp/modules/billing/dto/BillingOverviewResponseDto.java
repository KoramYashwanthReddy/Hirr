package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.dto.invoice.InvoiceResponseDto;
import com.hyrrapp.modules.billing.entity.BillingAccountType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Server-authoritative customer billing summary DTO.
 * Summarizes the account's current subscription, most recent payment,
 * most recent invoice, outstanding balances, and credit reserves.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BillingOverviewResponseDto {
    private Long billingAccountId;
    private Long companyId;
    private Long userId;
    private BillingAccountType accountType;
    private String currency;

    // Subscription snapshot
    private Long subscriptionId;
    private String currentPlanName;
    private String currentPlanCode;
    private String subscriptionStatus;
    private String billingInterval;
    private BigDecimal currentPrice;
    private LocalDateTime nextRenewalDate;
    private LocalDateTime periodEnd;

    // Recent Financial Activity
    private CustomerTransactionResponseDto latestPayment;
    private InvoiceResponseDto latestInvoice;

    // Financial Balances (Strictly Server-Authoritative)
    private BigDecimal outstandingAmount;
    private long totalInvoicesCount;
    private long pendingPaymentsCount;
    private long recentRefundsCount;
    private BigDecimal creditBalance;

    private boolean hasActiveRecoveryCase;
}
