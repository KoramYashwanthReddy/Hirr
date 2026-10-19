package com.hyrrapp.modules.billing.organization.dto;

import com.hyrrapp.modules.billing.dto.BillingMemberDto;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrganizationBillingOverviewDto {

    private Long companyId;
    private String companyName;
    private Long billingAccountId;
    private String accountNumber;
    private String accountStatus;
    private String currency;
    private String callerRole;

    private SubscriptionSummaryDto activeSubscription;
    private OrganizationBillingProfileDto billingProfile;
    private List<BillingMemberDto> billingMembers;
    private List<InvoiceSummaryItemDto> recentInvoices;
    private List<PaymentSummaryItemDto> recentPayments;
    private List<UsageMetricSummaryDto> usageSummaries;
    private List<String> availableActions;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class SubscriptionSummaryDto {
        private Long subscriptionId;
        private Long planId;
        private String planName;
        private String planCode;
        private String status;
        private LocalDateTime currentPeriodStart;
        private LocalDateTime currentPeriodEnd;
        private Boolean autoRenew;
        private BigDecimal price;
        private String billingInterval;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class InvoiceSummaryItemDto {
        private Long invoiceId;
        private String invoiceNumber;
        private BigDecimal totalAmount;
        private String currency;
        private String status;
        private LocalDateTime invoiceDate;
        private LocalDateTime dueDate;
        private String pdfUrl;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class PaymentSummaryItemDto {
        private Long paymentId;
        private String transactionReference;
        private BigDecimal amount;
        private String currency;
        private String status;
        private String paymentMethod;
        private LocalDateTime transactionDate;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class UsageMetricSummaryDto {
        private String metricKey;
        private String metricName;
        private BigDecimal currentUsage;
        private BigDecimal quotaLimit;
        private String unit;
        private BigDecimal percentageUsed;
        private Boolean isExceeded;
    }
}
