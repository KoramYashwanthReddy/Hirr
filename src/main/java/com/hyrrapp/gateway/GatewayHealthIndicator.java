package com.hyrrapp.gateway;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * Health indicator exposing Gateway operational readiness and route inventory.
 */
@Component("gatewayHealthIndicator")
@RequiredArgsConstructor
public class GatewayHealthIndicator implements HealthIndicator {

    private final GatewayProperties properties;
    private final GatewayRouteRegistry routeRegistry;

    @Override
    public Health health() {
        if (!properties.isEnabled()) {
            return Health.down().withDetail("status", "DISABLED").build();
        }

        long totalRoutes = routeRegistry.getAllRoutes().size();
        long remoteRoutes = routeRegistry.getAllRoutes().stream()
                .filter(r -> !"local".equalsIgnoreCase(r.getTarget()))
                .count();

        return Health.up()
                .withDetail("gatewayMode", "TRANSITIONAL_EMBEDDED_GATEWAY")
                .withDetail("headerSanitization", properties.isStripUntrustedHeaders() ? "ACTIVE" : "DISABLED")
                .withDetail("directInternalBlock", properties.isBlockDirectInternalAccess() ? "ENABLED" : "DISABLED")
                .withDetail("totalRoutes", totalRoutes)
                .withDetail("remoteRoutes", remoteRoutes)
                .withDetail("localRoutes", totalRoutes - remoteRoutes)
                .build();
    }
}
