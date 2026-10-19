package com.hyrrapp.modules.billing.payment;

import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Health and operational readiness evaluation of a payment provider adapter.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProviderHealthResult {
    private PaymentProviderType provider;
    private boolean healthy;
    private String environment;
    private long latencyMs;
    private String message;
    private LocalDateTime timestamp;
    private boolean configurationValid;
    private boolean credentialsConfigured;
}
