package com.hyrrapp.modules.billing.workspace;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.matrix.FeatureAccessEvaluationDto;
import com.hyrrapp.modules.billing.workspace.dto.ConsumeWorkspaceQuotaRequest;
import com.hyrrapp.modules.billing.workspace.dto.ConsumeWorkspaceQuotaResponse;
import com.hyrrapp.modules.billing.workspace.dto.WorkspaceFeatureQuotaDto;
import com.hyrrapp.modules.billing.workspace.dto.WorkspaceUsageSummaryDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/workspace")
@RequiredArgsConstructor
public class WorkspaceUsageController {

    private final WorkspaceUsageService workspaceUsageService;

    @GetMapping("/usage")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<WorkspaceUsageSummaryDto>> getWorkspaceUsage(
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        WorkspaceUsageSummaryDto summary = workspaceUsageService.getWorkspaceUsageSummary(companyId, principal);
        return ResponseEntity.ok(ApiResponse.success("Workspace usage summary retrieved successfully", summary));
    }

    @GetMapping("/usage/{featureCode}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<WorkspaceFeatureQuotaDto>> getFeatureQuota(
            @PathVariable String featureCode,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        WorkspaceFeatureQuotaDto quota = workspaceUsageService.getFeatureQuota(featureCode, companyId, principal);
        return ResponseEntity.ok(ApiResponse.success("Workspace feature quota retrieved successfully", quota));
    }

    @PostMapping("/usage/{featureCode}/consume")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ConsumeWorkspaceQuotaResponse>> consumeQuota(
            @PathVariable String featureCode,
            @Valid @RequestBody ConsumeWorkspaceQuotaRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        ConsumeWorkspaceQuotaResponse response = workspaceUsageService.consumeQuota(featureCode, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Quota consumed successfully", response));
    }

    @GetMapping("/features/evaluate")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<FeatureAccessEvaluationDto>> evaluateWorkspaceFeature(
            @RequestParam String featureCode,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        FeatureAccessEvaluationDto evaluation = workspaceUsageService.evaluateWorkspaceFeature(featureCode, companyId, principal);
        return ResponseEntity.ok(ApiResponse.success("Feature evaluation complete", evaluation));
    }
}
