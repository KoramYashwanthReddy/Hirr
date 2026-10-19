package com.hyrrapp.modules.billing.checkout;

import com.hyrrapp.modules.billing.entity.BillingAccountType;
import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Authoritative subscription confirmation response rendered after verified payment completion.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CheckoutConfirmationDto {

    private String checkoutReference;
    private CheckoutStatus checkoutStatus;
    private boolean verified;

    private Long subscriptionId;
    private String subscriptionReference;
    private SubscriptionStatus subscriptionStatus;
    private String planName;
    private String planCode;
    private BillingInterval billingInterval;

    private Long billingAccountId;
    private String billingAccountName;
    private BillingAccountType accountType;

    private Long paymentTransactionId;
    private String transactionNo;
    private String providerPaymentId;
    private BigDecimal amountPaid;
    private String currency;

    private Long invoiceId;
    private String invoiceNumber;
    private String invoiceDownloadUrl;

    private LocalDateTime currentPeriodStart;
    private LocalDateTime currentPeriodEnd;
    private String nextBillingDate;

    private boolean cancellable;
    private String message;
}
