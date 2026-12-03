package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import com.hyrrapp.modules.billing.payment.PaymentOrchestrationService;
import com.hyrrapp.modules.billing.payment.PaymentProviderConfig;
import com.hyrrapp.modules.billing.payment.PaymentStatusResult;
import com.hyrrapp.modules.billing.payment.ProviderHealthResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@Slf4j
public class PaymentAdminController {

    private final PaymentOrchestrationService paymentOrchestrationService;
    private final com.hyrrapp.modules.billing.security.verification.PaymentVerificationService paymentVerificationService;

    @GetMapping({"/api/v1/admin/billing/providers", "/api/super-admin/billing/providers"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<PaymentProviderConfig>>> getProviders() {
        return ResponseEntity.ok(ApiResponse.success("Payment providers retrieved",
                paymentOrchestrationService.getAdminProviderConfigs()));
    }

    @GetMapping({"/api/v1/admin/billing/providers/{provider}/health", "/api/super-admin/billing/providers/{provider}/health"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ProviderHealthResult>> checkProviderHealth(
            @PathVariable PaymentProviderType provider) {
        return ResponseEntity.ok(ApiResponse.success("Provider health check completed",
                paymentOrchestrationService.checkProviderHealth(provider)));
    }

    @PutMapping({"/api/v1/admin/billing/providers/{provider}/status", "/api/super-admin/billing/providers/{provider}/status"})
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN')")
    public ResponseEntity<ApiResponse<String>> setProviderStatus(
            @PathVariable PaymentProviderType provider,
            @RequestBody Map<String, Boolean> body,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        boolean enabled = body.getOrDefault("enabled", true);
        paymentOrchestrationService.setProviderEnabled(provider, enabled, actor);
        return ResponseEntity.ok(ApiResponse.success("Provider status updated successfully", "Provider " + provider + " enabled: " + enabled));
    }

    @PostMapping({"/api/v1/admin/billing/providers/default", "/api/super-admin/billing/providers/default"})
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN')")
    public ResponseEntity<ApiResponse<String>> setDefaultProvider(
            @RequestBody Map<String, String> body,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        String providerStr = body.get("provider");
        PaymentProviderType provider = PaymentProviderType.valueOf(providerStr.toUpperCase());
        paymentOrchestrationService.setDefaultProvider(provider, actor);
        return ResponseEntity.ok(ApiResponse.success("Default provider updated successfully", "Default provider set to " + provider));
    }

    @PostMapping({"/api/v1/admin/billing/transactions/{id}/refresh-status", "/api/super-admin/billing/transactions/{id}/refresh-status"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PaymentStatusResult>> refreshTransactionStatus(
            @PathVariable Long id,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Transaction status refreshed with provider",
                paymentOrchestrationService.refreshTransactionStatus(id, actor)));
    }

    @GetMapping({"/api/v1/admin/billing/payments/{orderId}/verification", "/api/super-admin/billing/payments/{orderId}/verification"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.billing.security.verification.PaymentVerificationResult>> getVerificationDetails(
            @PathVariable String orderId,
            Authentication auth) {
        return ResponseEntity.ok(ApiResponse.success("Authoritative payment verification details retrieved",
                paymentVerificationService.getVerificationStatus(orderId, auth)));
    }

    @PostMapping({"/api/v1/admin/billing/payments/{id}/reverify", "/api/super-admin/billing/payments/{id}/reverify"})
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN')")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.billing.security.verification.PaymentVerificationResult>> reverifyPayment(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body,
            Authentication auth) {
        String reason = body != null ? body.getOrDefault("reason", "Admin authorized re-verification") : "Admin authorized re-verification";
        return ResponseEntity.ok(ApiResponse.success("Payment re-verified through trusted cryptographic engine",
                paymentVerificationService.adminReverifyPayment(id, reason, auth)));
    }
}
