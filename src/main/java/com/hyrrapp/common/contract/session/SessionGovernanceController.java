package com.hyrrapp.common.contract.session;

import com.hyrrapp.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/session-governance")
@RequiredArgsConstructor
@PreAuthorize("@supportSecurityEvaluator.canViewContractDashboard()")
public class SessionGovernanceController {
    private final SessionGovernanceService service;

    @GetMapping("/policy")
    public ResponseEntity<ApiResponse<SessionGovernanceDtos.Policy>> policy() {
        return ResponseEntity.ok(ApiResponse.success("Session governance policy retrieved", service.policy()));
    }

    @GetMapping("/implementations")
    public ResponseEntity<ApiResponse<List<SessionGovernanceDtos.Implementation>>> implementations() {
        return ResponseEntity.ok(ApiResponse.success("Session implementations retrieved", service.implementations()));
    }

    @GetMapping("/readiness")
    public ResponseEntity<ApiResponse<SessionGovernanceDtos.Readiness>> readiness() {
        return ResponseEntity.ok(ApiResponse.success("Session readiness retrieved", service.readiness()));
    }
}
