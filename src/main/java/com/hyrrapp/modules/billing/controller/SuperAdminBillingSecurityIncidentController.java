package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.communication.resilience.CircuitBreaker;
import com.hyrrapp.common.communication.resilience.CircuitBreakerRegistry;
import com.hyrrapp.modules.billing.security.abuse.BillingRestrictionService;
import com.hyrrapp.modules.billing.security.abuse.BillingSecurityIncidentService;
import com.hyrrapp.modules.billing.security.abuse.RazorpayCircuitBreakerService;
import com.hyrrapp.modules.billing.security.abuse.dto.BillingAbuseDtos.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Super Admin Management Controller for Billing Security Incidents, Temporary Restrictions,
 * and Payment Gateway Circuit Breakers (Module 19).
 */
@RestController
@RequestMapping({"/api/v1/billing/admin/security", "/api/super-admin/billing/security"})
@RequiredArgsConstructor
@Slf4j
public class SuperAdminBillingSecurityIncidentController {

    private final BillingSecurityIncidentService incidentService;
    private final BillingRestrictionService restrictionService;

    @Autowired(required = false)
    private RazorpayCircuitBreakerService razorpayCircuitBreakerService;

    @Autowired(required = false)
    private CircuitBreakerRegistry circuitBreakerRegistry;

    @GetMapping("/incidents")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN') or hasAuthority('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Page<BillingSecurityIncidentDto>>> searchIncidents(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String incidentType,
            @RequestParam(required = false) String tenantId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        org.springframework.data.domain.Pageable safePageable = org.springframework.data.domain.PageRequest.of(
                pageable.getPageNumber(),
                Math.min(pageable.getPageSize(), 100),
                pageable.getSort()
        );
        Page<BillingSecurityIncidentDto> page = incidentService.searchIncidents(
                status, severity, incidentType, tenantId, startDate, endDate, safePageable
        );
        return ResponseEntity.ok(ApiResponse.success("Billing security incidents retrieved", page));
    }

    @GetMapping("/incidents/{incidentId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN') or hasAuthority('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<BillingSecurityIncidentDto>> getIncident(
            @PathVariable("incidentId") String incidentId
    ) {
        BillingSecurityIncidentDto dto = incidentService.getIncident(incidentId);
        if (dto == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(ApiResponse.success("Billing security incident retrieved", dto));
    }

    @PatchMapping("/incidents/{incidentId}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN') or hasAuthority('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<BillingSecurityIncidentDto>> updateIncidentStatus(
            @PathVariable("incidentId") String incidentId,
            @RequestBody UpdateIncidentStatusRequest request,
            Authentication auth
    ) {
        String operator = auth != null ? auth.getName() : "SUPER_ADMIN";
        BillingSecurityIncidentDto updated = incidentService.updateInvestigationStatus(incidentId, request, operator);
        return ResponseEntity.ok(ApiResponse.success("Incident status updated", updated));
    }

    @GetMapping("/restrictions")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN') or hasAuthority('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<BillingRestrictionDto>>> getActiveRestrictions() {
        List<BillingRestrictionDto> list = restrictionService.getActiveRestrictions();
        return ResponseEntity.ok(ApiResponse.success("Active billing restrictions retrieved", list));
    }

    @PostMapping("/restrictions")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN') or hasAuthority('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<BillingRestrictionDto>> createRestriction(
            @RequestBody CreateRestrictionRequest request,
            Authentication auth
    ) {
        String operator = auth != null ? auth.getName() : "SUPER_ADMIN";
        BillingRestrictionDto dto = restrictionService.applyRestriction(request, operator);
        return ResponseEntity.ok(ApiResponse.success("Temporary billing restriction applied", dto));
    }

    @DeleteMapping("/restrictions/{restrictionId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN') or hasAuthority('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Boolean>> releaseRestriction(
            @PathVariable("restrictionId") String restrictionId,
            @RequestBody(required = false) ReleaseRestrictionRequest request,
            Authentication auth
    ) {
        String operator = auth != null ? auth.getName() : "SUPER_ADMIN";
        String reason = request != null ? request.getReason() : "Administrative manual release";
        boolean released = restrictionService.releaseRestriction(restrictionId, operator, reason);
        return ResponseEntity.ok(ApiResponse.success(
                released ? "Restriction released" : "Restriction not found or already inactive",
                released
        ));
    }

    @GetMapping("/metrics")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN') or hasAuthority('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<BillingSecurityMetricsDto>> getMetrics() {
        BillingSecurityMetricsDto metrics = incidentService.getMetrics();
        return ResponseEntity.ok(ApiResponse.success("Billing security metrics retrieved", metrics));
    }

    @GetMapping("/circuit-breaker")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN') or hasAuthority('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<CircuitBreakerStatusDto>> getCircuitBreakerStatus() {
        String state = "CLOSED";
        int threshold = 5;

        if (razorpayCircuitBreakerService != null) {
            state = razorpayCircuitBreakerService.getState().name();
            threshold = razorpayCircuitBreakerService.getCircuitBreaker().getConfig().getFailureThreshold();
        }

        CircuitBreakerStatusDto dto = CircuitBreakerStatusDto.builder()
                .serviceName("razorpay")
                .state(state)
                .failureThreshold(threshold)
                .build();
        return ResponseEntity.ok(ApiResponse.success("Razorpay circuit breaker status retrieved", dto));
    }

    @PostMapping("/circuit-breaker/reset")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN') or hasAuthority('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<String>> resetCircuitBreaker() {
        if (razorpayCircuitBreakerService != null) {
            razorpayCircuitBreakerService.reset();
        }
        return ResponseEntity.ok(ApiResponse.success("Razorpay circuit breaker reset to CLOSED state", "CLOSED"));
    }
}
