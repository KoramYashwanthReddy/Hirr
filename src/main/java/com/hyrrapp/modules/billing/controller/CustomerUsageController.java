package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.metering.UsageAggregationService;
import com.hyrrapp.modules.billing.metering.UsageMeteringService;
import com.hyrrapp.modules.billing.metering.dto.AccountUsageSummaryDto;
import com.hyrrapp.modules.billing.metering.dto.MetricUsageSummaryDto;
import com.hyrrapp.modules.billing.metering.dto.UsageMetricDto;
import com.hyrrapp.modules.billing.metering.dto.UsageRecordDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/billing/usage")
@PreAuthorize("isAuthenticated()")
@RequiredArgsConstructor
public class CustomerUsageController {

    private final UsageAggregationService usageAggregationService;
    private final UsageMeteringService usageMeteringService;

    @GetMapping
    public ResponseEntity<ApiResponse<AccountUsageSummaryDto>> getUsageSummary(
            @RequestParam(required = false) Long billingAccountId,
            @RequestParam(required = false) Long companyId,
            Authentication auth
    ) {
        AccountUsageSummaryDto summary = usageAggregationService.getTenantUsageSummary(billingAccountId, companyId, auth);
        return ResponseEntity.ok(ApiResponse.success("Usage summary retrieved successfully", summary));
    }

    @GetMapping("/metrics")
    public ResponseEntity<ApiResponse<List<UsageMetricDto>>> getActiveMetrics() {
        List<UsageMetricDto> metrics = usageMeteringService.getActiveMetrics();
        return ResponseEntity.ok(ApiResponse.success("Active usage metrics retrieved successfully", metrics));
    }

    @GetMapping("/history")
    public ResponseEntity<ApiResponse<Page<UsageRecordDto>>> getUsageHistory(
            @RequestParam Long billingAccountId,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) String metricKey,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication auth
    ) {
        // Assert tenant ownership first
        usageAggregationService.getTenantUsageSummary(billingAccountId, companyId, auth);
        Page<UsageRecordDto> history = usageMeteringService.getHistoricalUsage(
                billingAccountId, metricKey, PageRequest.of(page, size)
        );
        return ResponseEntity.ok(ApiResponse.success("Usage history retrieved successfully", history));
    }

    @GetMapping("/{metricKey}")
    public ResponseEntity<ApiResponse<MetricUsageSummaryDto>> getMetricDetails(
            @PathVariable String metricKey,
            @RequestParam Long billingAccountId,
            @RequestParam(required = false) Long companyId,
            Authentication auth
    ) {
        usageAggregationService.getTenantUsageSummary(billingAccountId, companyId, auth);
        MetricUsageSummaryDto summary = usageAggregationService.getMetricUsageSummary(billingAccountId, metricKey);
        return ResponseEntity.ok(ApiResponse.success("Metric usage details retrieved successfully", summary));
    }
}
