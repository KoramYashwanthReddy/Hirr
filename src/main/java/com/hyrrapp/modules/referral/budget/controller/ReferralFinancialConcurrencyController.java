package com.hyrrapp.modules.referral.budget.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.budget.dto.ReferralConcurrencyDiagnosticsDto;
import com.hyrrapp.modules.referral.budget.service.ReferralFinancialConcurrencyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/referral/concurrency")
@RequiredArgsConstructor
@Slf4j
public class ReferralFinancialConcurrencyController {

    private final ReferralFinancialConcurrencyService concurrencyService;

    @GetMapping("/diagnostics")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'FINANCE_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralConcurrencyDiagnosticsDto>> getDiagnostics(Authentication authentication) {
        ReferralConcurrencyDiagnosticsDto diagnostics = concurrencyService.getDiagnostics();
        return ResponseEntity.ok(ApiResponse.success("Concurrency diagnostics retrieved successfully", diagnostics));
    }

    @PostMapping("/diagnostics/reset")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<String>> resetDiagnostics(Authentication authentication) {
        concurrencyService.resetDiagnostics();
        return ResponseEntity.ok(ApiResponse.success("Concurrency diagnostics reset successfully", "OK"));
    }
}
