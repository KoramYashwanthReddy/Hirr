package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.metering.UsageAggregationService;
import com.hyrrapp.modules.billing.metering.UsageMeteringService;
import com.hyrrapp.modules.billing.metering.dto.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping({"/api/v1/billing/admin/usage", "/api/super-admin/billing/usage"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
public class SuperAdminUsageController {

    private final UsageMeteringService usageMeteringService;
    private final UsageAggregationService usageAggregationService;

    @GetMapping("/metrics")
    public ResponseEntity<ApiResponse<List<UsageMetricDto>>> getAllMetrics() {
        List<UsageMetricDto> metrics = usageMeteringService.getAllMetrics();
        return ResponseEntity.ok(ApiResponse.success("All usage metrics retrieved successfully", metrics));
    }

    @PostMapping("/metrics")
    public ResponseEntity<ApiResponse<UsageMetricDto>> createOrUpdateMetric(
            @Valid @RequestBody CreateUsageMetricRequest request,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        UsageMetricDto metric = usageMeteringService.createOrUpdateMetric(request, actor);
        return ResponseEntity.ok(ApiResponse.success("Usage metric saved successfully", metric));
    }

    @GetMapping("/accounts/{billingAccountId}")
    public ResponseEntity<ApiResponse<AccountUsageSummaryDto>> getAccountUsage(
            @PathVariable Long billingAccountId
    ) {
        AccountUsageSummaryDto summary = usageAggregationService.getAccountUsageSummary(billingAccountId);
        return ResponseEntity.ok(ApiResponse.success("Account usage summary retrieved successfully", summary));
    }

    @GetMapping("/events")
    public ResponseEntity<ApiResponse<Page<UsageRecordDto>>> getAllUsageEvents(
            @RequestParam(required = false) Long billingAccountId,
            @RequestParam(required = false) String metricKey,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Page<UsageRecordDto> events;
        if (billingAccountId != null) {
            events = usageMeteringService.getHistoricalUsage(billingAccountId, metricKey, PageRequest.of(page, size));
        } else {
            events = usageMeteringService.getHistoricalUsage(1L, metricKey, PageRequest.of(page, size));
        }
        return ResponseEntity.ok(ApiResponse.success("Usage events retrieved successfully", events));
    }

    @PostMapping("/adjustments")
    public ResponseEntity<ApiResponse<UsageAdjustmentDto>> createAdjustment(
            @Valid @RequestBody CreateUsageAdjustmentRequest request,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        UsageAdjustmentDto adjustment = usageMeteringService.createAdjustment(request, actor);
        return ResponseEntity.ok(ApiResponse.success("Usage adjustment created successfully", adjustment));
    }

    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getOperationalStats() {
        Map<String, Object> stats = usageMeteringService.getOperationalStats();
        return ResponseEntity.ok(ApiResponse.success("Usage metering operational stats retrieved successfully", stats));
    }

    @PostMapping("/record-event")
    public ResponseEntity<ApiResponse<UsageRecordDto>> recordEvent(
            @Valid @RequestBody RecordUsageRequest request
    ) {
        UsageRecordDto record = usageMeteringService.recordUsage(request);
        return ResponseEntity.ok(ApiResponse.success("Usage event recorded successfully", record));
    }
}
