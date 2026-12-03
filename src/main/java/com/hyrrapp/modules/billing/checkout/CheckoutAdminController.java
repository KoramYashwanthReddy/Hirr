package com.hyrrapp.modules.billing.checkout;

import com.hyrrapp.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping({"/api/v1/admin/billing/checkouts", "/api/super-admin/billing/checkouts"})
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
public class CheckoutAdminController {

    private final CheckoutOrchestrationService checkoutService;

    @GetMapping
    public ResponseEntity<ApiResponse<Page<CheckoutSessionDto>>> listCheckouts(
            @ModelAttribute CheckoutFilterCriteria criteria,
            Pageable pageable) {
        Page<CheckoutSessionDto> page = checkoutService.listAdminCheckouts(criteria, pageable);
        return ResponseEntity.ok(ApiResponse.success("Admin checkouts retrieved", page));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<CheckoutSessionDto>> getCheckout(@PathVariable Long id) {
        CheckoutSessionDto session = checkoutService.getAdminCheckout(id);
        return ResponseEntity.ok(ApiResponse.success("Admin checkout retrieved", session));
    }

    @PostMapping("/expire-sweeper")
    public ResponseEntity<ApiResponse<Map<String, Object>>> triggerExpirationSweep() {
        int count = checkoutService.processExpiredCheckouts();
        return ResponseEntity.ok(ApiResponse.success("Expiration sweep executed", Map.of(
                "expiredCount", count,
                "message", "Expired " + count + " pending checkout sessions past TTL"
        )));
    }

    @PostMapping("/{id}/expire")
    public ResponseEntity<ApiResponse<CheckoutSessionDto>> manuallyExpireCheckout(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body,
            Authentication auth) {
        String reason = body != null ? body.get("reason") : "Manually expired by Super Admin";
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        CheckoutSessionDto expired = checkoutService.adminExpireCheckout(id, reason, actor);
        return ResponseEntity.ok(ApiResponse.success("Checkout manually expired", expired));
    }
}
