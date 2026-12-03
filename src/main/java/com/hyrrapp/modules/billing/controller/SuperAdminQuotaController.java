package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.quota.QuotaEvaluationService;
import com.hyrrapp.modules.billing.quota.dto.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping({"/api/v1/billing/admin/quotas", "/api/super-admin/billing/quotas"})
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
public class SuperAdminQuotaController {

    private final QuotaEvaluationService quotaEvaluationService;

    @GetMapping("/policies")
    public ResponseEntity<ApiResponse<Page<QuotaPolicyDto>>> listPolicies(
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size
    ) {
        Page<QuotaPolicyDto> policies = quotaEvaluationService.listQuotaPolicies(PageRequest.of(page, size, Sort.by("id").descending()));
        return ResponseEntity.ok(ApiResponse.success("Quota policies retrieved", policies));
    }

    @PostMapping("/policies")
    public ResponseEntity<ApiResponse<QuotaPolicyDto>> upsertPolicy(@Valid @RequestBody CreateQuotaPolicyRequest request) {
        QuotaPolicyDto saved = quotaEvaluationService.upsertQuotaPolicy(request);
        return ResponseEntity.ok(ApiResponse.success("Quota policy saved successfully", saved));
    }

    @GetMapping("/accounts/{billingAccountId}")
    public ResponseEntity<ApiResponse<AccountQuotaSummaryDto>> getAccountQuotaStatus(@PathVariable("billingAccountId") Long billingAccountId) {
        AccountQuotaSummaryDto summary = quotaEvaluationService.getAccountQuotaSummary(null, null);
        return ResponseEntity.ok(ApiResponse.success("Account quota status retrieved", summary));
    }

    @GetMapping("/reservations")
    public ResponseEntity<ApiResponse<Page<QuotaReservationDto>>> listReservations(
            @RequestParam(value = "billingAccountId", required = false) Long billingAccountId,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size
    ) {
        Page<QuotaReservationDto> reservations = quotaEvaluationService.listReservations(billingAccountId, PageRequest.of(page, size));
        return ResponseEntity.ok(ApiResponse.success("Quota reservations retrieved", reservations));
    }

    @PostMapping("/reservations/{reservationId}/release")
    public ResponseEntity<ApiResponse<QuotaReservationDto>> adminReleaseReservation(
            @PathVariable("reservationId") Long reservationId,
            @RequestParam(value = "reason", defaultValue = "Administrative manual release") String reason
    ) {
        // Find reservation key
        Page<QuotaReservationDto> page = quotaEvaluationService.listReservations(null, PageRequest.of(0, 100));
        QuotaReservationDto target = page.getContent().stream()
                .filter(r -> r.getId().equals(reservationId))
                .findFirst()
                .orElse(null);

        if (target != null) {
            QuotaReservationDto released = quotaEvaluationService.releaseReservation(target.getReservationKey(), target.getBillingAccountId(), target.getMetricKey(), reason);
            return ResponseEntity.ok(ApiResponse.success("Reservation released by admin", released));
        }
        return ResponseEntity.notFound().build();
    }

    @PostMapping("/reservations/cleanup")
    public ResponseEntity<ApiResponse<Integer>> cleanupExpiredReservations() {
        int count = quotaEvaluationService.cleanupExpiredReservations();
        return ResponseEntity.ok(ApiResponse.success("Expired reservations cleaned up: " + count, count));
    }

    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getQuotaStats() {
        Map<String, Object> stats = quotaEvaluationService.getQuotaOperationalStats();
        return ResponseEntity.ok(ApiResponse.success("Quota operational stats retrieved", stats));
    }
}
