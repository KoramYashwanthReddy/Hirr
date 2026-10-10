package com.hyrrapp.modules.billing.exception;

import lombok.Getter;

@Getter
public class UsageLimitExceededException extends RuntimeException {

    private final String feature;
    private final int currentUsage;
    private final int configuredLimit;
    private final int remainingUsage;
    private final String upgradeUrl;

    public UsageLimitExceededException(String feature, int currentUsage, int configuredLimit, String message) {
        super(message);
        this.feature = feature;
        this.currentUsage = currentUsage;
        this.configuredLimit = configuredLimit;
        this.remainingUsage = Math.max(0, configuredLimit - currentUsage);
        this.upgradeUrl = "/app/superadmin/billing/";
    }
}
