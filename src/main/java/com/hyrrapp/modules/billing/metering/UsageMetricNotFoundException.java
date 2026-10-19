package com.hyrrapp.modules.billing.metering;

import lombok.Getter;

@Getter
public class UsageMetricNotFoundException extends RuntimeException {

    private final String metricKey;

    public UsageMetricNotFoundException(String metricKey) {
        super("Usage metric definition not found for key: " + metricKey);
        this.metricKey = metricKey;
    }
}
