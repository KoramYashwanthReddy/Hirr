package com.hyrrapp.gateway.ratelimit;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * Enterprise configuration properties for Edge API Gateway Rate Limiting (Module 12).
 */
@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.gateway.rate-limit")
public class GatewayRateLimitProperties {

    /**
     * Whether edge rate limiting is enabled at the API gateway.
     */
    private boolean enabled = true;

    /**
     * Key prefix for rate-limit keys in Redis (aligns with HirrApp namespace standard).
     */
    private String keyPrefix = "hirr:rate:edge:";

    /**
     * Number of trusted reverse-proxy hops when inspecting X-Forwarded-For header.
     * 1 means the immediately adjacent proxy is trusted. 0 means ignore X-Forwarded-For.
     */
    private int trustedProxyHops = 1;

    /**
     * Whether abuse-sensitive endpoints (like auth) fail-closed when Redis is completely down.
     */
    private boolean failClosedOnSensitive = true;

    /** Password guesses allowed for one normalized login identifier across all source IPs. */
    private int authAccountLoginLimit = 10;

    /** Window duration for account-keyed password login protection. */
    private int authAccountLoginWindowSeconds = 900;

    /**
     * Default window in seconds for tiers where windowSeconds is not specified.
     */
    private int defaultWindowSeconds = 60;

    /**
     * Maximum capacity of local fallback bucket map under degraded mode.
     */
    private int maxLocalFallbackBuckets = 10_000;

    /**
     * Tier-specific rate limiting configurations.
     */
    private Map<String, TierConfig> tiers = new HashMap<>();

    public GatewayRateLimitProperties() {
        initDefaultTiers();
    }

    private void initDefaultTiers() {
        // 1. Authentication tier: Strict brute-force protection (10 req/min, burst 15, fail-closed)
        tiers.put("auth", new TierConfig(10, 60, 15, true));

        // 2. Search tier: High compute cost queries (30 req/min, burst 45, fail-open with local fallback)
        tiers.put("search", new TierConfig(30, 60, 45, false));

        // 3. Document / Resume Upload tier: Heavy payload protection (10 req/min, burst 15, fail-closed)
        tiers.put("upload", new TierConfig(10, 60, 15, true));

        // 4. Admin tier: Administrative console operations (60 req/min, burst 90, fail-closed)
        tiers.put("admin", new TierConfig(60, 60, 90, true));

        // 5. Standard tier: General API operations (120 req/min, burst 180, fail-open with local fallback)
        tiers.put("standard", new TierConfig(120, 60, 180, false));

        // 6. Default tier fallback
        tiers.put("default", new TierConfig(120, 60, 180, false));
    }

    public TierConfig getTierConfig(String tierName) {
        if (tierName == null) {
            return tiers.get("default");
        }
        return tiers.getOrDefault(tierName.trim().toLowerCase(), tiers.get("default"));
    }

    @Data
    public static class TierConfig {
        private int limit;
        private int windowSeconds;
        private int burst;
        private boolean failClosed;

        public TierConfig() {
            this(120, 60, 180, false);
        }

        public TierConfig(int limit, int windowSeconds, int burst, boolean failClosed) {
            this.limit = limit;
            this.windowSeconds = windowSeconds > 0 ? windowSeconds : 60;
            this.burst = burst >= limit ? burst : limit;
            this.failClosed = failClosed;
        }
    }
}
