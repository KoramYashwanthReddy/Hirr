package com.hyrrapp.notification.enforcement;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * Module 28: Configuration Properties for Notification Platform Rate Limiting.
 */
@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.notification.rate-limit")
public class NotificationRateLimitProperties {

    private boolean enabled = true;
    private boolean failClosedOnSensitive = false;
    private int defaultWindowSeconds = 60;
    private int maxLocalEntries = 1000;

    private Map<String, TierConfig> tiers = new HashMap<>();

    public NotificationRateLimitProperties() {
        initDefaultTiers();
    }

    private void initDefaultTiers() {
        tiers.put("RATE_LIMIT_CRITICAL_SECURITY", new TierConfig(30, 60, 10));
        tiers.put("RATE_LIMIT_STANDARD_TRANSACTIONAL", new TierConfig(120, 60, 30));
        tiers.put("RATE_LIMIT_TIMELY_REMINDER", new TierConfig(60, 60, 15));
        tiers.put("RATE_LIMIT_GOVERNANCE", new TierConfig(60, 60, 15));
        tiers.put("RATE_LIMIT_WEBHOOK_DISPATCH", new TierConfig(300, 60, 50));
        tiers.put("RATE_LIMIT_LOW_PRIORITY_BATCH", new TierConfig(30, 60, 5));
        tiers.put("RATE_LIMIT_REALTIME", new TierConfig(200, 60, 50));
    }

    public TierConfig getTierConfig(String tier) {
        if (tier != null && tiers.containsKey(tier)) {
            return tiers.get(tier);
        }
        return tiers.getOrDefault("RATE_LIMIT_STANDARD_TRANSACTIONAL", new TierConfig(120, 60, 30));
    }

    @Data
    public static class TierConfig {
        private int limit;
        private int windowSeconds;
        private int burstCapacity;

        public TierConfig() {
            this(120, 60, 30);
        }

        public TierConfig(int limit, int windowSeconds, int burstCapacity) {
            this.limit = limit;
            this.windowSeconds = windowSeconds;
            this.burstCapacity = burstCapacity;
        }
    }
}

