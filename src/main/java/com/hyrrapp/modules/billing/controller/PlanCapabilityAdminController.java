package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.capability.BillingFeatureAuditEventEntity;
import com.hyrrapp.modules.billing.capability.PlanCapabilityService;
import com.hyrrapp.modules.billing.capability.UnifiedFeatureAccessService;
import com.hyrrapp.modules.billing.capability.dto.*;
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

@Slf4j
@RestController
@RequestMapping({"/api/super-admin/billing/capabilities", "/api/v1/billing/admin/capabilities"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
public class PlanCapabilityAdminController {

    private final PlanCapabilityService planCapabilityService;
    private final UnifiedFeatureAccessService unifiedFeatureAccessService;

    @GetMapping("/plans/{planId}/versions/{versionId}")
    public ResponseEntity<ApiResponse<List<PlanCapabilityDto>>> getCapabilitiesForVersion(
            @PathVariable Long planId,
            @PathVariable Long versionId
    ) {
        List<PlanCapabilityDto> capabilities = planCapabilityService.getCapabilitiesForPlanVersion(versionId);
        return ResponseEntity.ok(ApiResponse.success("Plan capabilities retrieved successfully", capabilities));
    }

    @PostMapping("/plans/{planId}/versions/{versionId}")
    public ResponseEntity<ApiResponse<PlanCapabilityDto>> upsertCapability(
            @PathVariable Long planId,
            @PathVariable Long versionId,
            @Valid @RequestBody UpsertPlanCapabilityRequest request,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        PlanCapabilityDto dto = planCapabilityService.upsertPlanCapability(versionId, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Plan capability saved successfully", dto));
    }

    @DeleteMapping("/plans/{planId}/versions/{versionId}/{featureCode}")
    public ResponseEntity<ApiResponse<Void>> deleteCapability(
            @PathVariable Long planId,
            @PathVariable Long versionId,
            @PathVariable String featureCode,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        planCapabilityService.deletePlanCapability(versionId, featureCode, actor);
        return ResponseEntity.ok(ApiResponse.success("Plan capability removed successfully", null));
    }

    @PostMapping("/plans/{planId}/versions/{targetVersionId}/clone-from/{sourceVersionId}")
    public ResponseEntity<ApiResponse<List<PlanCapabilityDto>>> cloneCapabilities(
            @PathVariable Long planId,
            @PathVariable Long targetVersionId,
            @PathVariable Long sourceVersionId,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        List<PlanCapabilityDto> cloned = planCapabilityService.cloneCapabilities(sourceVersionId, targetVersionId, actor);
        return ResponseEntity.ok(ApiResponse.success("Plan capabilities cloned successfully", cloned));
    }

    @GetMapping("/dependencies")
    public ResponseEntity<ApiResponse<List<FeatureDependencyDto>>> getAllDependencies(
            @RequestParam(required = false) String featureCode
    ) {
        List<FeatureDependencyDto> list = (featureCode != null && !featureCode.isBlank())
                ? planCapabilityService.getDependenciesForFeature(featureCode)
                : planCapabilityService.getAllDependencies();
        return ResponseEntity.ok(ApiResponse.success("Feature dependencies retrieved successfully", list));
    }

    @PostMapping("/dependencies")
    public ResponseEntity<ApiResponse<FeatureDependencyDto>> addDependency(
            @Valid @RequestBody CreateFeatureDependencyRequest request,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        FeatureDependencyDto dto = planCapabilityService.addDependency(request, actor);
        return ResponseEntity.ok(ApiResponse.success("Feature dependency created successfully", dto));
    }

    @DeleteMapping("/dependencies/{dependencyId}")
    public ResponseEntity<ApiResponse<Void>> removeDependency(
            @PathVariable Long dependencyId,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        planCapabilityService.removeDependency(dependencyId, actor);
        return ResponseEntity.ok(ApiResponse.success("Feature dependency removed successfully", null));
    }

    @PostMapping("/emergency-disable")
    public ResponseEntity<ApiResponse<Void>> emergencyDisable(
            @Valid @RequestBody EmergencyDisableFeatureRequest request,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        planCapabilityService.emergencyDisableFeature(request, actor);
        return ResponseEntity.ok(ApiResponse.success("Emergency kill switch executed for feature: " + request.getFeatureKey(), null));
    }

    @GetMapping("/audit")
    public ResponseEntity<ApiResponse<Page<BillingFeatureAuditEventEntity>>> getAuditHistory(
            @RequestParam(required = false) String featureKey,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Page<BillingFeatureAuditEventEntity> history = planCapabilityService.getAuditHistoryPaged(
                featureKey,
                PageRequest.of(page, size)
        );
        return ResponseEntity.ok(ApiResponse.success("Feature audit events retrieved successfully", history));
    }

    @PostMapping("/evaluate-composite")
    public ResponseEntity<ApiResponse<CompositeFeatureDecisionDto>> evaluateComposite(
            @Valid @RequestBody CompositeFeatureEvaluationRequest request,
            Authentication auth
    ) {
        CompositeFeatureDecisionDto decision = unifiedFeatureAccessService.evaluateAccess(request, auth);
        return ResponseEntity.ok(ApiResponse.success("Diagnostic composite feature evaluation complete", decision));
    }
}
