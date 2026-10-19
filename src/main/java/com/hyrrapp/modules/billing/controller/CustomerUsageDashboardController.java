package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.dto.dashboard.DashboardFeatureAccessDto;
import com.hyrrapp.modules.billing.dto.dashboard.UsageDashboardSummaryDto;
import com.hyrrapp.modules.billing.dto.dashboard.UsageTrendsDto;
import com.hyrrapp.modules.billing.service.SubscriptionUsageDashboardService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/billing/usage-dashboard")
@PreAuthorize("isAuthenticated()")
@RequiredArgsConstructor
public class CustomerUsageDashboardController {

    private final SubscriptionUsageDashboardService dashboardService;

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<UsageDashboardSummaryDto>> getDashboardSummary(
            @RequestParam(value = "companyId", required = false) Long companyId,
            @RequestParam(value = "billingAccountId", required = false) Long billingAccountId,
            Authentication auth
    ) {
        UsageDashboardSummaryDto summary = dashboardService.getDashboardSummary(companyId, billingAccountId, auth);
        return ResponseEntity.ok(ApiResponse.success("Usage dashboard summary retrieved successfully", summary));
    }

    @GetMapping("/trends")
    public ResponseEntity<ApiResponse<UsageTrendsDto>> getUsageTrends(
            @RequestParam(value = "companyId", required = false) Long companyId,
            @RequestParam(value = "billingAccountId", required = false) Long billingAccountId,
            @RequestParam(value = "range", defaultValue = "30d") String range,
            Authentication auth
    ) {
        UsageTrendsDto trends = dashboardService.getUsageTrends(companyId, billingAccountId, range, auth);
        return ResponseEntity.ok(ApiResponse.success("Usage trends retrieved successfully", trends));
    }

    @GetMapping("/features")
    public ResponseEntity<ApiResponse<List<DashboardFeatureAccessDto>>> getFeatureAccessList(
            @RequestParam(value = "companyId", required = false) Long companyId,
            @RequestParam(value = "billingAccountId", required = false) Long billingAccountId,
            Authentication auth
    ) {
        List<DashboardFeatureAccessDto> features = dashboardService.getFeatureAccessList(companyId, billingAccountId, auth);
        return ResponseEntity.ok(ApiResponse.success("Feature access list retrieved successfully", features));
    }
}
