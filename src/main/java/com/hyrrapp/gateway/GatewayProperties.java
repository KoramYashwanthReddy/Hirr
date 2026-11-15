package com.hyrrapp.gateway;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Enterprise configuration properties for HirrApp API Gateway.
 */
@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.gateway")
public class GatewayProperties {

    private boolean enabled = true;
    private String publicApiPrefix = "/api";
    private boolean stripUntrustedHeaders = true;
    private boolean blockDirectInternalAccess = false;
    private int defaultConnectTimeoutMs = 3000;
    private int defaultReadTimeoutMs = 5000;
    private Cors cors = new Cors();
    private Map<String, GatewayRouteDefinition> routes = new LinkedHashMap<>();

    @Data
    public static class Cors {
        private List<String> allowedOrigins = List.of(
                "http://localhost:3000",
                "http://localhost:5500",
                "http://localhost:8080"
        );
        private List<String> allowedMethods = List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS");
        private List<String> allowedHeaders = List.of(
                "Authorization",
                "Content-Type",
                "X-Requested-With",
                "Accept",
                "Origin",
                "X-Request-ID",
                "X-Correlation-ID",
                "Idempotency-Key",
                "X-Idempotency-Key",
                "traceparent"
        );
        private List<String> exposedHeaders = List.of(
                "Authorization",
                "X-Request-ID",
                "X-Correlation-ID",
                "Idempotency-Key",
                "X-Idempotency-Key",
                "traceparent",
                "X-Total-Count"
        );
        private boolean allowCredentials = true;
        private long maxAge = 3600L;
    }
}
