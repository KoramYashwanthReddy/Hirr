package com.hyrrapp.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.billing.dto.EntitlementResponse;
import com.hyrrapp.billing.service.BillingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/billing")
@RequiredArgsConstructor
public class InternalBillingController {

    private final BillingService billingService;

    @GetMapping("/entitlements/{companyId}")
    public ResponseEntity<ApiResponse<EntitlementResponse>> getCompanyEntitlements(
            @PathVariable("companyId") Long companyId) {
        EntitlementResponse entitlements = billingService.getEntitlements(companyId);
        return ResponseEntity.ok(ApiResponse.success("Entitlements resolved successfully", entitlements));
    }
}
