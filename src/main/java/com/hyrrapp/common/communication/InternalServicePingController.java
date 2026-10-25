package com.hyrrapp.common.communication;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

/**
 * Standard internal service health, discovery, and diagnostic ping endpoint.
 * Protected by InternalServiceSecurityFilter and accessible only by verified internal callers.
 */
@RestController
@RequestMapping("/internal/v1")
public class InternalServicePingController {

    private final InternalServiceProperties properties;

    public InternalServicePingController(InternalServiceProperties properties) {
        this.properties = properties;
    }

    @GetMapping("/ping")
    public ResponseEntity<Map<String, Object>> ping() {
        return ResponseEntity.ok(Map.of(
                "status", "UP",
                "service", properties.getLocalServiceName(),
                "timestamp", Instant.now().toString(),
                "tenantId", InternalTenantContext.getTenantId() != null ? InternalTenantContext.getTenantId() : "NONE"
        ));
    }
}
