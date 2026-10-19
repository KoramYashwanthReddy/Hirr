package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.quota.QuotaEvaluationService;
import com.hyrrapp.modules.billing.quota.dto.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import com.hyrrapp.modules.billing.security.SubscriptionAuthorizationService;

@RestController
@RequestMapping("/api/v1/billing/quotas")
@RequiredArgsConstructor
@Slf4j
public class CustomerQuotaController {

    private final QuotaEvaluationService quotaEvaluationService;
    private final SubscriptionAuthorizationService authorizationService;

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<AccountQuotaSummaryDto>> getQuotaSummary(
            @RequestParam(value = "companyId", required = false) Long companyId,
            Authentication auth
    ) {
        AccountQuotaSummaryDto summary = quotaEvaluationService.getAccountQuotaSummary(companyId, auth);
        return ResponseEntity.ok(ApiResponse.success("Quota summary retrieved successfully", summary));
    }

    @GetMapping("/{metricKey}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<QuotaStatusDto>> getMetricQuotaStatus(
            @PathVariable("metricKey") String metricKey,
            @RequestParam(value = "companyId", required = false) Long companyId,
            Authentication auth
    ) {
        QuotaStatusDto status = quotaEvaluationService.getMetricQuotaStatus(companyId, metricKey, auth);
        return ResponseEntity.ok(ApiResponse.success("Metric quota status retrieved", status));
    }

    @PostMapping("/evaluate")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<QuotaEvaluationResult>> evaluateQuota(
            @Valid @RequestBody QuotaEvaluationRequest request,
            Authentication auth
    ) {
        QuotaEvaluationResult result = quotaEvaluationService.evaluateQuota(request, auth);
        return ResponseEntity.ok(ApiResponse.success("Quota evaluation completed", result));
    }

    @GetMapping("/warnings")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<QuotaStatusDto>>> getNearLimitWarnings(
            @RequestParam(value = "companyId", required = false) Long companyId,
            Authentication auth
    ) {
        List<QuotaStatusDto> warnings = quotaEvaluationService.getNearLimitWarnings(companyId, auth);
        return ResponseEntity.ok(ApiResponse.success("Quota warnings retrieved", warnings));
    }

    @PostMapping("/reserve")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<QuotaReservationDto>> reserveQuota(
            @Valid @RequestBody QuotaReservationRequest request,
            Authentication auth
    ) {
        QuotaReservationDto reservation = quotaEvaluationService.reserveQuota(request, auth);
        return ResponseEntity.ok(ApiResponse.success("Quota reserved successfully", reservation));
    }

    @PostMapping("/release")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<QuotaReservationDto>> releaseReservation(
            @RequestParam("reservationKey") String reservationKey,
            @RequestParam("billingAccountId") Long billingAccountId,
            @RequestParam("metricKey") String metricKey,
            @RequestParam(value = "reason", required = false) String reason,
            Authentication auth
    ) {
        authorizationService.assertCanAccessQuota(auth, billingAccountId, "RELEASE_QUOTA_RESERVATION");
        QuotaReservationDto released = quotaEvaluationService.releaseReservation(reservationKey, billingAccountId, metricKey, reason);
        return ResponseEntity.ok(ApiResponse.success("Quota reservation released", released));
    }
}
