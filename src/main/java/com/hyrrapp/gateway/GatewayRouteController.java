package com.hyrrapp.gateway;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Gateway administrative and diagnostics endpoint for inspecting registered routes,
 * destination targets, rate limits, and operational parameters.
 */
@RestController
@RequestMapping("/api/v1/gateway")
@RequiredArgsConstructor
public class GatewayRouteController {

    private final GatewayProperties properties;
    private final GatewayRouteRegistry routeRegistry;

    @GetMapping("/routes")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN', 'SECURITY_ADMIN')")
    public ResponseEntity<Map<String, Object>> getRegisteredRoutes() {
        List<GatewayRouteDefinition> routes = routeRegistry.getAllRoutes();
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("status", "SUCCESS");
        response.put("total", routes.size());
        response.put("routes", routes);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/info")
    public ResponseEntity<Map<String, Object>> getGatewayInfo() {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("service", "HirrApp API Gateway");
        info.put("version", "v1.0.0");
        info.put("architecture", "Transitional In-App Gateway Router");
        info.put("headerSanitizationActive", properties.isStripUntrustedHeaders());
        info.put("corsAllowedOrigins", properties.getCors().getAllowedOrigins());
        return ResponseEntity.ok(info);
    }
}
