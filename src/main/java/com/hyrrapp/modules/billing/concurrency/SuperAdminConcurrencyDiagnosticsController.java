package com.hyrrapp.modules.billing.concurrency;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Super Admin controller providing real-time observability into database integrity,
 * lock contention, optimistic concurrency collisions, and duplicate-prevention metrics.
 */
@RestController
@RequestMapping("/api/v1/admin/concurrency-diagnostics")
@RequiredArgsConstructor
@Slf4j
public class SuperAdminConcurrencyDiagnosticsController {

    private final SubscriptionConcurrencyService concurrencyService;
    private final BillingOwnershipGuard billingOwnershipGuard;

    @GetMapping("/metrics")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ConcurrencyDiagnosticsDto>> getConcurrencyMetrics(Authentication auth) {
        billingOwnershipGuard.assertSuperAdmin(auth);
        ConcurrencyDiagnosticsDto diagnostics = concurrencyService.getDiagnostics();
        return ResponseEntity.ok(ApiResponse.success("Concurrency diagnostics metrics retrieved successfully", diagnostics));
    }

    @GetMapping("/recent-conflicts")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<ConcurrencyConflictRegistry.ConcurrencyConflictEvent>>> getRecentConflicts(Authentication auth) {
        billingOwnershipGuard.assertSuperAdmin(auth);
        List<ConcurrencyConflictRegistry.ConcurrencyConflictEvent> events = concurrencyService.getDiagnostics().getRecentEvents();
        return ResponseEntity.ok(ApiResponse.success("Recent concurrency conflict events retrieved", events));
    }

    @PostMapping("/reset")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> resetConcurrencyMetrics(Authentication auth) {
        billingOwnershipGuard.assertSuperAdmin(auth);
        concurrencyService.resetDiagnostics();
        log.info("[Module 36 Concurrency] Concurrency conflict diagnostics reset by Super Admin");
        return ResponseEntity.ok(ApiResponse.success("Concurrency diagnostics reset successfully", null));
    }
}
