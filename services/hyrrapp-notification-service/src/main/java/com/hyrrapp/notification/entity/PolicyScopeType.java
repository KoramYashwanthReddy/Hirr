package com.hyrrapp.notification.entity;

/**
 * Module 17: Supported Notification Policy Scopes with explicit specificity rank.
 * Higher specificityRank wins before evaluating numeric precedence within the same tier.
 */
public enum PolicyScopeType {
    GLOBAL_DEFAULT(100),
    COMMUNICATION_PURPOSE(200),
    NOTIFICATION_TYPE(300),
    TENANT_SCOPED(400);

    private final int specificityRank;

    PolicyScopeType(int specificityRank) {
        this.specificityRank = specificityRank;
    }

    public int getSpecificityRank() {
        return specificityRank;
    }
}

