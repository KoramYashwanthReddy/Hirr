package com.hyrrapp.modules.billing.idempotency;

import com.hyrrapp.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping({"/api/super-admin/billing/idempotency", "/api/v1/admin/operation-coordination"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
public class PaymentIdempotencyAdminController {

    private final IdempotencyService idempotencyService;

    @GetMapping
    public ResponseEntity<ApiResponse<Page<BillingIdempotencyEntity>>> listRecords(
            @RequestParam(required = false) IdempotencyRecordStatus status,
            @RequestParam(required = false) IdempotencyOperationType operationType,
            @RequestParam(required = false) String scope,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageRequest pageRequest = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<BillingIdempotencyEntity> records = idempotencyService.listRecords(status, operationType, scope, pageRequest);
        return ResponseEntity.ok(ApiResponse.success("Idempotency records retrieved", records));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<BillingIdempotencyEntity>> getRecordDetail(@PathVariable Long id) {
        BillingIdempotencyEntity record = idempotencyService.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Idempotency record not found: " + id));
        return ResponseEntity.ok(ApiResponse.success("Idempotency record retrieved", record));
    }

    @PostMapping("/{id}/reconcile")
    public ResponseEntity<ApiResponse<BillingIdempotencyEntity>> reconcileRecord(
            @PathVariable Long id,
            @RequestParam(defaultValue = "ALLOW_RETRY") String resolution,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "super-admin";
        BillingIdempotencyEntity reconciled = idempotencyService.reconcile(id, resolution, actor);
        return ResponseEntity.ok(ApiResponse.success("Idempotency record successfully reconciled", reconciled));
    }

    @PostMapping("/recover")
    public ResponseEntity<ApiResponse<Map<String, Object>>> recoverStaleOperations() {
        int recovered = idempotencyService.recoverStaleOperations();
        return ResponseEntity.ok(ApiResponse.success("Stale operation recovery executed", Map.of("recoveredCount", recovered)));
    }

    @GetMapping({"/stats", "/metrics"})
    public ResponseEntity<ApiResponse<Map<String, Object>>> getLiveStats() {
        Map<String, Object> stats = idempotencyService.getLiveStats();
        return ResponseEntity.ok(ApiResponse.success("Live idempotency statistics retrieved", stats));
    }
}
