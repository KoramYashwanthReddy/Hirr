package com.hyrrapp.gateway.ratelimit;

import com.hyrrapp.gateway.GatewayRouteDefinition;
import com.hyrrapp.gateway.GatewayUserPrincipal;
import com.fasterxml.jackson.databind.JsonNode;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.util.HexFormat;

/**
 * Core edge rate limiting evaluator for the HirrApp API Gateway (Module 12).
 * Determines caller identity (authenticated user ID vs. validated client IP),
 * maps request routes to configured rate-limit tiers, and executes atomic Redis enforcement.
 */
@Slf4j
@Service
public class GatewayRateLimiter {

    private static final com.fasterxml.jackson.databind.ObjectMapper JSON = new com.fasterxml.jackson.databind.ObjectMapper();
    private static final String ACCOUNT_LOGIN_TIER = "auth-account-login";

    private final GatewayRateLimitProperties properties;
    private final RedisRateLimitOperations operations;
    private final ClientIpResolver clientIpResolver;
    private final MeterRegistry meterRegistry;
    private final String accountKeySecret;

    public GatewayRateLimiter(
            GatewayRateLimitProperties properties,
            RedisRateLimitOperations operations,
            ClientIpResolver clientIpResolver) {
        this(properties, operations, clientIpResolver, null, null);
    }

    public GatewayRateLimiter(
            GatewayRateLimitProperties properties,
            RedisRateLimitOperations operations,
            ClientIpResolver clientIpResolver,
            @Autowired(required = false) MeterRegistry meterRegistry) {
        this(properties, operations, clientIpResolver, meterRegistry, null);
    }

    @Autowired
    public GatewayRateLimiter(
            GatewayRateLimitProperties properties,
            RedisRateLimitOperations operations,
            ClientIpResolver clientIpResolver,
            @Autowired(required = false) MeterRegistry meterRegistry,
            @Value("${hyrrapp.jwt.secret:${JWT_SECRET:}}") String accountKeySecret) {
        this.properties = properties != null ? properties : new GatewayRateLimitProperties();
        this.operations = operations;
        this.clientIpResolver = clientIpResolver != null ? clientIpResolver : new ClientIpResolver();
        this.meterRegistry = meterRegistry;
        this.accountKeySecret = accountKeySecret;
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
        return evaluate(request, route, principal, null);
    }

    public RateLimitResult evaluate(HttpServletRequest request, GatewayRouteDefinition route,
                                    GatewayUserPrincipal principal, byte[] requestBody) {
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

        String loginIdentifier = result.isAllowed() ? extractLoginIdentifier(request, requestBody) : null;
        if (loginIdentifier != null) {
            String accountKey = properties.getKeyPrefix() + ACCOUNT_LOGIN_TIER + ":" + hmac(loginIdentifier);
            RateLimitResult accountResult = operations.tryConsume(
                    accountKey,
                    ACCOUNT_LOGIN_TIER,
                    properties.getAuthAccountLoginLimit(),
                    properties.getAuthAccountLoginWindowSeconds(),
                    true
            );
            if (meterRegistry != null) {
                meterRegistry.counter("hyrrapp.gateway.ratelimit.requests.total",
                        "tier", ACCOUNT_LOGIN_TIER,
                        "outcome", accountResult.isAllowed() ? "allowed" : "rejected").increment();
            }
            if (!accountResult.isAllowed()) {
                log.warn("Account-keyed password login rate limit exceeded [key={}, path={}].", accountKey, uri);
                return accountResult;
            }
        }

        return result;
    }

    private String extractLoginIdentifier(HttpServletRequest request, byte[] requestBody) {
        String path = request.getRequestURI();
        if (!"POST".equalsIgnoreCase(request.getMethod())
                || !("/api/auth/login".equals(path) || "/api/v1/identity/login".equals(path))
                || requestBody == null || requestBody.length == 0) {
            return null;
        }
        try {
            JsonNode email = JSON.readTree(requestBody).path("email");
            if (!email.isTextual()) {
                return null;
            }
            String normalized = email.asText().trim().toLowerCase(java.util.Locale.ROOT);
            return normalized.isBlank() ? null : normalized;
        } catch (Exception ignored) {
            // Let the identity service return its normal malformed-request response.
            return null;
        }
    }

    private String hmac(String value) {
        try {
            if (accountKeySecret == null || accountKeySecret.isBlank()) {
                throw new IllegalStateException("Gateway JWT secret is required to derive account rate-limit keys");
            }
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(accountKeySecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(("hirr-auth-account-rate-limit-v1:" + value)
                    .getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("Could not derive account rate-limit key", ex);
        }
    }

    private String resolveTier(GatewayRouteDefinition route, String uri) {
        // Authentication traffic is security-sensitive even when a route is supplied
        // with an accidental or stale lower tier in external route configuration.
        if (isAuthenticationPath(uri)) {
            return "auth";
        }

        if (route != null && route.getRateLimitTier() != null && !route.getRateLimitTier().isBlank()) {
            return route.getRateLimitTier().trim().toLowerCase();
        }

        if (uri.contains("/search/") || uri.endsWith("/search")) {
            return "search";
        } else if (uri.contains("/upload") || uri.contains("/documents/")) {
            return "upload";
        } else if (uri.startsWith("/api/admin/") || uri.startsWith("/api/super-admin/") || uri.startsWith("/api/v1/superadmin/")) {
            return "admin";
        }

        return "standard";
    }

    private boolean isAuthenticationPath(String uri) {
        return uri != null && (uri.equals("/api/auth") || uri.startsWith("/api/auth/")
                || uri.equals("/api/v1/identity") || uri.startsWith("/api/v1/identity/"));
    }

    public GatewayRateLimitProperties getProperties() {
        return properties;
    }

    public RedisRateLimitOperations getOperations() {
        return operations;
    }
}
