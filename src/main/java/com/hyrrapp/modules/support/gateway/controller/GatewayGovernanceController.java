package com.hyrrapp.modules.support.gateway.controller;

import com.hyrrapp.modules.support.gateway.dto.*;
import com.hyrrapp.modules.support.gateway.service.GatewayGovernanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/gateway")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class GatewayGovernanceController {

    private final GatewayGovernanceService gatewayGovernanceService;

    @GetMapping("/summary")
    public ResponseEntity<GatewaySummaryDto> getSummary() {
        return ResponseEntity.ok(gatewayGovernanceService.getSummary());
    }

    @GetMapping("/routes")
    public ResponseEntity<List<GatewayRouteDto>> getAllRoutes(@RequestParam(required = false) String group) {
        if (group != null && !group.isBlank()) {
            return ResponseEntity.ok(gatewayGovernanceService.getRoutesByGroup(group));
        }
        return ResponseEntity.ok(gatewayGovernanceService.getAllRoutes());
    }

    @GetMapping("/routes/{id}")
    public ResponseEntity<GatewayRouteDto> getRouteById(@PathVariable String id) {
        return gatewayGovernanceService.getRouteById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/policies/rate-limiting")
    public ResponseEntity<List<RateLimitingPolicyDto>> getRateLimitingPolicies() {
        return ResponseEntity.ok(gatewayGovernanceService.getRateLimitingPolicies());
    }

    @GetMapping("/policies/http-security")
    public ResponseEntity<HttpSecurityPolicyDto> getHttpSecurityPolicy() {
        return ResponseEntity.ok(gatewayGovernanceService.getHttpSecurityPolicy());
    }

    @GetMapping("/validate")
    public ResponseEntity<GatewayRouteValidationReportDto> validateGatewayGovernance() {
        return ResponseEntity.ok(gatewayGovernanceService.validateGatewayGovernance());
    }
}

