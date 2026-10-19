package com.hyrrapp.modules.company.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.company.dto.VerificationAlertStatusDto;
import com.hyrrapp.modules.company.dto.VerificationOperationalHealthDto;
import com.hyrrapp.modules.company.service.VerificationOperationalHealthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Enterprise Operational Health, Telemetry, and Alerting Controller (Module 29).
 * Strictly restricted to authorized administrative personnel (SUPER_ADMIN, ADMIN).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/verification/operations")
@RequiredArgsConstructor
public class VerificationOperationalHealthController {

    private final VerificationOperationalHealthService healthService;

    /**
     * Retrieves overall operational health, subsystem statuses, and queue metrics.
     */
    @GetMapping("/health")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<VerificationOperationalHealthDto>> getOperationalHealth() {
        VerificationOperationalHealthDto health = healthService.getOperationalHealth();
        return ResponseEntity.ok(ApiResponse.success("Verification operational health retrieved", health));
    }

    /**
     * Retrieves low-cardinality live metrics snapshot.
     */
    @GetMapping("/metrics")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getOperationalMetrics() {
        Map<String, Object> metrics = healthService.getOperationalMetrics();
        return ResponseEntity.ok(ApiResponse.success("Verification operational metrics retrieved", metrics));
    }

    /**
     * Retrieves database connection pool utilization details.
     */
    @GetMapping("/pool")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getConnectionPoolStatus() {
        Map<String, Object> pool = healthService.getConnectionPoolStats();
        return ResponseEntity.ok(ApiResponse.success("Database connection pool status retrieved", pool));
    }

    /**
     * Evaluates operational alerting conditions and thresholds.
     */
    @GetMapping("/alerts")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<VerificationAlertStatusDto>> getAlertStatus() {
        VerificationAlertStatusDto alertStatus = healthService.evaluateAlertRules();
        return ResponseEntity.ok(ApiResponse.success("Verification operational alert status evaluated", alertStatus));
    }
}
