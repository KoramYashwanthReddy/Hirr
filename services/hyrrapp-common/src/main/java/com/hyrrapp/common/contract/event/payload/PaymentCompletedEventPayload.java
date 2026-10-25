package com.hyrrapp.common.contract.event.payload;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Payload for "billing.payment.completed" Kafka domain event.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PaymentCompletedEventPayload {
    private String transactionId;
    private Long companyId;
    private String planId;
    private Long amountCents;
    private String currency;
    private String invoiceNumber;
    private Instant completedAt;
}
