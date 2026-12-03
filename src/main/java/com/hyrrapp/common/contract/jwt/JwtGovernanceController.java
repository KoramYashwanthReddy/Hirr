package com.hyrrapp.common.contract.jwt;

import com.hyrrapp.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/jwt-governance")
@RequiredArgsConstructor
@PreAuthorize("@supportSecurityEvaluator.canViewContractDashboard()")
public class JwtGovernanceController {
    private final JwtGovernanceService service;

    @GetMapping("/policy")
    public ResponseEntity<ApiResponse<JwtGovernanceDtos.Policy>> policy() { return ResponseEntity.ok(ApiResponse.success("JWT governance policy retrieved", service.policy())); }

    @GetMapping("/implementations")
    public ResponseEntity<ApiResponse<List<JwtGovernanceDtos.Implementation>>> implementations() { return ResponseEntity.ok(ApiResponse.success("JWT implementations retrieved", service.implementations())); }
}
