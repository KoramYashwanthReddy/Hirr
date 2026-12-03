package com.hyrrapp.common.incident.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.incident.dto.Phase01SecurityGateDtos;
import com.hyrrapp.common.incident.service.Phase01SecurityGateService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/support/security-readiness")
@RequiredArgsConstructor
@PreAuthorize("@supportSecurityEvaluator.canViewIncidentDashboard()")
public class Phase01SecurityGateController {
    private final Phase01SecurityGateService service;

    @GetMapping("/phase-01")
    public ResponseEntity<ApiResponse<Phase01SecurityGateDtos.Gate>> phase01() {
        return ResponseEntity.ok(ApiResponse.success("Phase 01 security readiness evaluated", service.evaluate()));
    }
}
