package com.hyrrapp.modules.billing.quota;

import lombok.Getter;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

import java.math.BigDecimal;

@Getter
@ResponseStatus(HttpStatus.FORBIDDEN)
public class QuotaExceededException extends RuntimeException {

    private final String metricKey;
    private final BigDecimal currentUsage;
    private final BigDecimal configuredLimit;
    private final BigDecimal requestedQuantity;

    public QuotaExceededException(String metricKey, BigDecimal currentUsage, BigDecimal configuredLimit, BigDecimal requestedQuantity) {
        super(String.format("Quota exceeded for metric '%s'. Current usage: %s, Limit: %s, Requested: %s",
                metricKey, currentUsage, configuredLimit, requestedQuantity));
        this.metricKey = metricKey;
        this.currentUsage = currentUsage;
        this.configuredLimit = configuredLimit;
        this.requestedQuantity = requestedQuantity;
    }
}
