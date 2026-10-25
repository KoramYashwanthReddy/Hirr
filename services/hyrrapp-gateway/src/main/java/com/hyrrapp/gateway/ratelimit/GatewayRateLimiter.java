package com.hyrrapp.gateway.ratelimit;

import com.hyrrapp.gateway.GatewayRouteDefinition;
import com.hyrrapp.gateway.GatewayUserPrincipal;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Core edge rate limiting evaluator for the HirrApp API Gateway (Module 12).
 * Determines caller identity (authenticated user ID vs. validated client IP),
 * maps request routes to configured rate-limit tiers, and executes atomic Redis enforcement.
 */
@Slf4j
@Service
public class GatewayRateLimiter {

    private final GatewayRateLimitProperties properties;
    private final RedisRateLimitOperations operations;
    private final ClientIpResolver clientIpResolver;
    private final MeterRegistry meterRegistry;

    public GatewayRateLimiter(
            GatewayRateLimitProperties properties,
            RedisRateLimitOperations operations,
            ClientIpResolver clientIpResolver) {
        this(properties, operations, clientIpResolver, null);
    }

    @Autowired
    public GatewayRateLimiter(
            GatewayRateLimitProperties properties,
            RedisRateLimitOperations operations,
            ClientIpResolver clientIpResolver,
            @Autowired(required = false) MeterRegistry meterRegistry) {
        this.properties = properties != null ? properties : new GatewayRateLimitProperties();
        this.operations = operations;
        this.clientIpResolver = clientIpResolver != null ? clientIpResolver : new ClientIpResolver();
        this.meterRegistry = meterRegistry;
    }

    /**
     * Evaluates rate limiting for an incoming gateway request.
     *
     * @param request   incoming servlet request
     * @param route     matched gateway route definition (optional)
     * @param principal authenticated user principal from JWT (optional)
     * @return RateLimitResult indicating allowed/rejected status and remaining quota
     */
    public RateLimitResult evaluate(HttpServletRequest request, GatewayRouteDefinition route, GatewayUserPrincipal principal) {
        if (!properties.isEnabled()) {
            return RateLimitResult.allowed("disabled", 10000, 10000, 60, false, "disabled");
        }

        String uri = request.getRequestURI();

        // Internal service routes and actuator health probes are strictly exempted
        if (uri.startsWith("/internal/") || uri.startsWith("/actuator/")) {
            return RateLimitResult.allowed("exempted", 10000, 10000, 60, false, "exempted");
        }

        String tier = resolveTier(route, uri);
        GatewayRateLimitProperties.TierConfig tierConfig = properties.getTierConfig(tier);

        // Derive trusted rate limit identity (Module 12 / AC-06, AC-07)
        String identity;
        if (principal != null && principal.getUserId() != null) {
            identity = "user:" + principal.getUserId();
        } else {
            String clientIp = clientIpResolver.resolveClientIp(request, properties.getTrustedProxyHops());
            identity = "ip:" + clientIp;
        }

        String redisKey = properties.getKeyPrefix() + tier + ":" + identity;

        RateLimitResult result = operations.tryConsume(
                redisKey,
                tier,
                tierConfig.getLimit(),
                tierConfig.getWindowSeconds(),
                tierConfig.isFailClosed()
        );

        if (meterRegistry != null) {
            meterRegistry.counter(
                    "hyrrapp.gateway.ratelimit.requests.total",
                    "tier", tier,
                    "outcome", result.isAllowed() ? "allowed" : "rejected"
            ).increment();
        }

        if (!result.isAllowed()) {
            log.warn("Edge rate limit EXCEEDED for key [{}] on path: {} (tier: {}, limit: {}/{}s, retryAfter: {}s)",
                    redisKey, uri, tier, tierConfig.getLimit(), tierConfig.getWindowSeconds(), result.getResetSeconds());
        }

        return result;
    }

    private String resolveTier(GatewayRouteDefinition route, String uri) {
        if (route != null && route.getRateLimitTier() != null && !route.getRateLimitTier().isBlank()) {
            return route.getRateLimitTier().trim().toLowerCase();
        }

        if (uri.startsWith("/api/auth/")) {
            return "auth";
        } else if (uri.contains("/search/") || uri.endsWith("/search")) {
            return "search";
        } else if (uri.contains("/upload") || uri.contains("/documents/")) {
            return "upload";
        } else if (uri.startsWith("/api/admin/") || uri.startsWith("/api/super-admin/") || uri.startsWith("/api/v1/superadmin/")) {
            return "admin";
        }

        return "standard";
    }

    public GatewayRateLimitProperties getProperties() {
        return properties;
    }

    public RedisRateLimitOperations getOperations() {
        return operations;
    }
}
