package com.hyrrapp.modules.billing.payment;

import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Set;

/**
 * Safe presentation of payment provider configuration without exposing private server-side secrets.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentProviderConfig {
    private PaymentProviderType provider;
    private String displayName;
    private boolean enabled;
    private boolean isDefault;
    private String environment; // "SANDBOX" or "LIVE"
    private String publicClientKey;
    private boolean secretConfigured;
    private String maskedSecret;
    private boolean webhookSecretConfigured;
    private String maskedWebhookSecret;
    private Set<String> supportedCurrencies;
    private Set<String> supportedPaymentMethods;
    private LocalDateTime lastHealthCheckAt;
    private String healthStatus;
    private Long latencyMs;
    private String safeConfigurationSummary;

    public static String mask(String secret) {
        if (secret == null || secret.isBlank()) {
            return "UNCONFIGURED";
        }
        int len = secret.length();
        if (len <= 4) {
            return "****";
        }
        return secret.substring(0, 3) + "..." + secret.substring(len - 4);
    }
}
