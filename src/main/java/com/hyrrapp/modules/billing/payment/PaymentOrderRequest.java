package com.hyrrapp.modules.billing.payment;

import com.hyrrapp.modules.billing.entity.PlanAudience;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Validated server-authoritative request passed to a PaymentProviderAdapter to create a provider order.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentOrderRequest {
    private Long internalTransactionId;
    private String transactionNo;
    private Long billingAccountId;
    private Long customerId;
    private PlanAudience customerType;
    private String customerName;
    private String customerEmail;
    private Long planId;
    private String planCode;
    private String planName;
    private BigDecimal amount;
    private String currency;
    private String description;
    private String idempotencyKey;
    private Map<String, String> notes;
}
