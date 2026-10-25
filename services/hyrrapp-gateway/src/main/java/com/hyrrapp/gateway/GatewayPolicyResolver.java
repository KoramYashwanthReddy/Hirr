package com.hyrrapp.gateway;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Resolves effective connection timeouts, read timeouts, and request body size limits
 * for a matched GatewayRouteDefinition based on route-level overrides and GatewayProperties.
 */
@Component
@RequiredArgsConstructor
public class GatewayPolicyResolver {

    private final GatewayProperties properties;

    public int resolveConnectTimeout(GatewayRouteDefinition route) {
        if (route == null) {
            return properties.getDefaultConnectTimeoutMs();
        }
        if (route.getConnectTimeoutMs() != null && route.getConnectTimeoutMs() > 0) {
            return route.getConnectTimeoutMs();
        }
        String profile = route.getTimeoutProfile() != null ? route.getTimeoutProfile().toUpperCase() : "STANDARD_API";
        GatewayProperties.TimeoutConfig cfg = properties.getTimeouts();
        return switch (profile) {
            case "FAST_API" -> cfg.getFastApiConnectTimeoutMs();
            case "COMPLEX_API" -> cfg.getComplexApiConnectTimeoutMs();
            case "UPLOAD" -> cfg.getUploadConnectTimeoutMs();
            case "DOWNLOAD" -> cfg.getDownloadConnectTimeoutMs();
            case "WEBHOOK" -> cfg.getWebhookConnectTimeoutMs();
            default -> cfg.getStandardApiConnectTimeoutMs();
        };
    }

    public int resolveReadTimeout(GatewayRouteDefinition route) {
        if (route == null) {
            return properties.getDefaultReadTimeoutMs();
        }
        if (route.getReadTimeoutMs() != null && route.getReadTimeoutMs() > 0) {
            return route.getReadTimeoutMs();
        }
        if (route.getTimeoutMs() > 0 && route.getTimeoutMs() != 3000) {
            return route.getTimeoutMs();
        }
        String profile = route.getTimeoutProfile() != null ? route.getTimeoutProfile().toUpperCase() : "STANDARD_API";
        GatewayProperties.TimeoutConfig cfg = properties.getTimeouts();
        return switch (profile) {
            case "FAST_API" -> cfg.getFastApiReadTimeoutMs();
            case "COMPLEX_API" -> cfg.getComplexApiReadTimeoutMs();
            case "UPLOAD" -> cfg.getUploadReadTimeoutMs();
            case "DOWNLOAD" -> cfg.getDownloadReadTimeoutMs();
            case "WEBHOOK" -> cfg.getWebhookReadTimeoutMs();
            default -> cfg.getStandardApiReadTimeoutMs();
        };
    }

    public long resolveMaxBodySize(GatewayRouteDefinition route) {
        if (route == null) {
            return properties.getLimits().getMaxDefaultBodySizeBytes();
        }
        if (route.getMaxBodySizeBytes() != null && route.getMaxBodySizeBytes() > 0) {
            return route.getMaxBodySizeBytes();
        }
        String profile = route.getBodyLimitProfile() != null ? route.getBodyLimitProfile().toUpperCase() : "STANDARD";
        GatewayProperties.ResourceLimitConfig cfg = properties.getLimits();
        return switch (profile) {
            case "AUTH" -> cfg.getMaxAuthBodySizeBytes();
            case "FORM" -> cfg.getMaxFormBodySizeBytes();
            case "UPLOAD" -> cfg.getMaxUploadBodySizeBytes();
            default -> cfg.getMaxDefaultBodySizeBytes();
        };
    }
}
