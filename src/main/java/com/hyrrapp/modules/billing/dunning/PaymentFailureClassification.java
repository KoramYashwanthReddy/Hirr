package com.hyrrapp.modules.billing.dunning;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Normalized result of a classified payment failure.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentFailureClassification {

    private PaymentFailureCategory category;
    private boolean retryable;
    private boolean customerActionRequired;
    private boolean unknownOutcome;
    private NextPermittedAction nextPermittedAction;
    private String sanitizedCustomerMessage;
    private String diagnosticReason;
    private String providerErrorCode;
    private LocalDateTime timestamp;
}
