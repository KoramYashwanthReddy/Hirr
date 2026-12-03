package com.hyrrapp.modules.billing.planbuilder;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.dto.PlanVersionDto;
import com.hyrrapp.modules.billing.dto.publishing.*;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.PlanStatus;
import com.hyrrapp.modules.billing.planbuilder.dto.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping({"/api/v1/superadmin/subscription/plan-builder", "/api/super-admin/subscription/plan-builder"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
public class SuperAdminPlanBuilderController {

    private final DynamicPlanBuilderService planBuilderService;
    private final com.hyrrapp.modules.billing.service.PlanVersionGovernanceService governanceService;

    @GetMapping("/plans")
    public ResponseEntity<ApiResponse<List<PlanSummaryDto>>> getManageablePlans(
            @RequestParam(required = false) PlanAudience audience
    ) {
        List<PlanSummaryDto> plans = planBuilderService.getManageablePlans(audience);
        return ResponseEntity.ok(ApiResponse.success("Subscription plans retrieved successfully", plans));
    }

    @GetMapping("/plans/{planId}")
    public ResponseEntity<ApiResponse<PlanConfigurationDto>> getPlanConfiguration(@PathVariable Long planId) {
        PlanConfigurationDto config = planBuilderService.getPlanConfiguration(planId);
        return ResponseEntity.ok(ApiResponse.success("Plan configuration retrieved successfully", config));
    }

    @PostMapping("/plans/{planId}/review")
    public ResponseEntity<ApiResponse<PlanConfigurationReviewDto>> reviewConfigurationChanges(
            @PathVariable Long planId,
            @Valid @RequestBody SavePlanConfigurationRequest request
    ) {
        request.setPlanId(planId);
        PlanConfigurationReviewDto review = planBuilderService.reviewConfigurationChanges(planId, request);
        return ResponseEntity.ok(ApiResponse.success("Configuration changes reviewed successfully", review));
    }

    @PutMapping("/plans/{planId}")
    public ResponseEntity<ApiResponse<PlanConfigurationDto>> savePlanConfiguration(
            @PathVariable Long planId,
            @Valid @RequestBody SavePlanConfigurationRequest request,
            Authentication auth
    ) {
        request.setPlanId(planId);
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        PlanConfigurationDto saved = planBuilderService.savePlanConfiguration(request, actor);
        return ResponseEntity.ok(ApiResponse.success("Plan configuration persisted successfully", saved));
    }

    @GetMapping("/compare")
    public ResponseEntity<ApiResponse<PlanComparisonDto>> comparePlans(
            @RequestParam Long planIdA,
            @RequestParam Long planIdB
    ) {
        PlanComparisonDto comparison = planBuilderService.comparePlans(planIdA, planIdB);
        return ResponseEntity.ok(ApiResponse.success("Plan comparison generated successfully", comparison));
    }

    @PostMapping("/plans")
    public ResponseEntity<ApiResponse<PlanSummaryDto>> createPlan(
            @Valid @RequestBody CreatePlanRequest request,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        PlanSummaryDto created = planBuilderService.createPlan(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Subscription plan created successfully", created));
    }

    @PatchMapping("/plans/{planId}/status")
    public ResponseEntity<ApiResponse<PlanSummaryDto>> updatePlanStatus(
            @PathVariable Long planId,
            @RequestParam PlanStatus status,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        PlanSummaryDto updated = planBuilderService.updatePlanStatus(planId, status, actor);
        return ResponseEntity.ok(ApiResponse.success("Plan status updated successfully", updated));
    }

    @DeleteMapping("/plans/{planId}")
    public ResponseEntity<ApiResponse<Void>> deletePlan(
            @PathVariable String planId,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        planBuilderService.deletePlanPermanently(planId, actor);
        return ResponseEntity.ok(ApiResponse.success("Subscription plan permanently deleted successfully", null));
    }

    // =========================================================================
    // MODULE 59: CONFIGURATION VERSIONING, AUDIT, APPROVAL & SAFE PROPAGATION
    // =========================================================================

    @GetMapping("/plans/{planId}/versions")
    public ResponseEntity<ApiResponse<List<PlanVersionDto>>> getPlanVersions(@PathVariable Long planId) {
        List<PlanVersionDto> versions = governanceService.getPlanVersionHistory(planId);
        return ResponseEntity.ok(ApiResponse.success("Plan version history retrieved successfully", versions));
    }

    @GetMapping("/plans/{planId}/versions/{versionId}")
    public ResponseEntity<ApiResponse<PlanVersionDto>> getVersionDetails(
            @PathVariable Long planId,
            @PathVariable Long versionId
    ) {
        PlanVersionDto version = governanceService.getVersionDetails(planId, versionId);
        return ResponseEntity.ok(ApiResponse.success("Version details retrieved successfully", version));
    }

    @PostMapping("/plans/{planId}/versions/draft")
    public ResponseEntity<ApiResponse<PlanVersionDto>> createOrUpdateDraftVersion(
            @PathVariable Long planId,
            @Valid @RequestBody(required = false) SavePlanConfigurationRequest request,
            @RequestParam(required = false) String changeNotes,
            Authentication auth
    ) {
        if (request == null) {
            request = SavePlanConfigurationRequest.builder().planId(planId).build();
        } else {
            request.setPlanId(planId);
        }
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        PlanVersionDto draft = governanceService.createOrUpdateDraftVersion(planId, request, changeNotes, actor);
        return ResponseEntity.ok(ApiResponse.success("Draft version saved and validated successfully", draft));
    }

    @GetMapping("/plans/{planId}/versions/{versionId}/preview")
    public ResponseEntity<ApiResponse<PlanVersionDiffDto>> previewVersionDiff(
            @PathVariable Long planId,
            @PathVariable Long versionId
    ) {
        PlanVersionDiffDto diff = governanceService.previewVersionDiffAndImpact(planId, versionId);
        return ResponseEntity.ok(ApiResponse.success("Version diff and subscriber impact analyzed successfully", diff));
    }

    @PostMapping("/plans/{planId}/versions/{versionId}/validate")
    public ResponseEntity<ApiResponse<PlanValidationResultDto>> validateVersion(
            @PathVariable Long planId,
            @PathVariable Long versionId
    ) {
        PlanValidationResultDto result = governanceService.validateVersion(planId, versionId);
        return ResponseEntity.ok(ApiResponse.success("Version validated successfully", result));
    }

    @PostMapping("/plans/{planId}/versions/{versionId}/submit")
    public ResponseEntity<ApiResponse<PlanVersionDto>> submitForApproval(
            @PathVariable Long planId,
            @PathVariable Long versionId,
            @RequestParam(required = false) String changeNotes,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        PlanVersionDto submitted = governanceService.submitForApproval(planId, versionId, changeNotes, actor);
        return ResponseEntity.ok(ApiResponse.success("Plan version submitted for approval", submitted));
    }

    @PostMapping("/plans/{planId}/versions/{versionId}/approve")
    public ResponseEntity<ApiResponse<PlanVersionDto>> approveVersion(
            @PathVariable Long planId,
            @PathVariable Long versionId,
            @RequestBody(required = false) PlanApprovalRequest request,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        PlanVersionDto approved = governanceService.approveVersion(planId, versionId, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Plan version approved successfully", approved));
    }

    @PostMapping("/plans/{planId}/versions/{versionId}/reject")
    public ResponseEntity<ApiResponse<PlanVersionDto>> rejectVersion(
            @PathVariable Long planId,
            @PathVariable Long versionId,
            @RequestParam(required = false, defaultValue = "Changes rejected by administrator") String reason,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        PlanVersionDto rejected = governanceService.rejectVersion(planId, versionId, reason, actor);
        return ResponseEntity.ok(ApiResponse.success("Plan version rejected and returned to draft", rejected));
    }

    @PostMapping("/plans/{planId}/versions/{versionId}/activate")
    public ResponseEntity<ApiResponse<PlanVersionDto>> activateApprovedVersion(
            @PathVariable Long planId,
            @PathVariable Long versionId,
            @RequestParam(required = false) Long expectedPlanVersion,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        PlanVersionDto activated = governanceService.activateApprovedVersion(planId, versionId, expectedPlanVersion, actor);
        return ResponseEntity.ok(ApiResponse.success("Plan version activated and propagated successfully", activated));
    }

    @PostMapping("/plans/{planId}/versions/{versionId}/restore")
    public ResponseEntity<ApiResponse<PlanVersionDto>> restoreHistoricalVersion(
            @PathVariable Long planId,
            @PathVariable Long versionId,
            @RequestParam(required = false) String reason,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        PlanVersionDto restoredDraft = governanceService.restoreHistoricalVersion(planId, versionId, reason, actor);
        return ResponseEntity.ok(ApiResponse.success("Historical version restored into new forward draft", restoredDraft));
    }

    @PostMapping("/plans/{planId}/versions/{versionId}/schedule")
    public ResponseEntity<ApiResponse<PlanVersionDto>> schedulePublication(
            @PathVariable Long planId,
            @PathVariable Long versionId,
            @Valid @RequestBody SchedulePublicationRequest request,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        PlanVersionDto scheduled = governanceService.schedulePublication(planId, versionId, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Plan version scheduled for publication", scheduled));
    }

    @PostMapping("/plans/{planId}/versions/{versionId}/deprecate")
    public ResponseEntity<ApiResponse<PlanVersionDto>> deprecateVersion(
            @PathVariable Long planId,
            @PathVariable Long versionId,
            @RequestParam(required = false) String reason,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        PlanVersionDto deprecated = governanceService.deprecateVersion(planId, versionId, reason, actor);
        return ResponseEntity.ok(ApiResponse.success("Plan version soft-deprecated successfully", deprecated));
    }

    @PostMapping("/plans/{planId}/versions/{versionId}/retire")
    public ResponseEntity<ApiResponse<PlanVersionDto>> retireVersion(
            @PathVariable Long planId,
            @PathVariable Long versionId,
            @RequestParam(required = false) String reason,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        PlanVersionDto retired = governanceService.retireVersion(planId, versionId, reason, actor);
        return ResponseEntity.ok(ApiResponse.success("Plan version retired successfully", retired));
    }
}

