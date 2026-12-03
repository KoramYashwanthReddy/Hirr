package com.hyrrapp.modules.superadmin.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.dto.PlanVersionDto;
import com.hyrrapp.modules.billing.dto.publishing.*;
import com.hyrrapp.modules.billing.service.ControlledPlanPublishingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/super-admin/billing/publishing")
@PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class ControlledPlanPublishingController {

    private final ControlledPlanPublishingService publishingService;

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<PlanPublishingOverviewDto>> getOverview() {
        PlanPublishingOverviewDto overview = publishingService.getPublishingOverview();
        return ResponseEntity.ok(ApiResponse.success("Plan publishing overview retrieved", overview));
    }

    @PostMapping("/plans/{versionId}/validate")
    public ResponseEntity<ApiResponse<PlanValidationResultDto>> validateDraft(@PathVariable Long versionId) {
        PlanValidationResultDto result = publishingService.validateDraftVersion(versionId);
        return ResponseEntity.ok(ApiResponse.success("Plan validation executed", result));
    }

    @GetMapping("/plans/{draftVersionId}/diff")
    public ResponseEntity<ApiResponse<PlanVersionDiffDto>> previewDiff(@PathVariable Long draftVersionId) {
        PlanVersionDiffDto diff = publishingService.previewVersionDiff(draftVersionId);
        return ResponseEntity.ok(ApiResponse.success("Plan version diff preview generated", diff));
    }

    @PostMapping("/plans/{versionId}/submit-approval")
    public ResponseEntity<ApiResponse<PlanVersionDto>> submitForApproval(
            @PathVariable Long versionId,
            @RequestBody(required = false) Map<String, String> body,
            Authentication auth) {
        String notes = body != null ? body.get("notes") : null;
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        PlanVersionDto dto = publishingService.submitForApproval(versionId, notes, actor);
        return ResponseEntity.ok(ApiResponse.success("Plan submitted for publication approval", dto));
    }

    @PostMapping("/plans/{versionId}/approve")
    public ResponseEntity<ApiResponse<PlanVersionDto>> approveVersion(
            @PathVariable Long versionId,
            @RequestBody(required = false) PlanApprovalRequest request,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        PlanVersionDto dto = publishingService.approveVersion(versionId, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Plan version approved for publication", dto));
    }

    @PostMapping("/plans/{versionId}/reject")
    public ResponseEntity<ApiResponse<PlanVersionDto>> rejectVersion(
            @PathVariable Long versionId,
            @RequestBody(required = false) Map<String, String> body,
            Authentication auth) {
        String reason = body != null ? body.get("reason") : "Draft rejected by administrator";
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        PlanVersionDto dto = publishingService.rejectVersion(versionId, reason, actor);
        return ResponseEntity.ok(ApiResponse.success("Plan version rejected and reverted to DRAFT", dto));
    }

    @PostMapping("/plans/{versionId}/schedule")
    public ResponseEntity<ApiResponse<PlanVersionDto>> schedulePublication(
            @PathVariable Long versionId,
            @Valid @RequestBody SchedulePublicationRequest request,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        PlanVersionDto dto = publishingService.schedulePublication(versionId, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Plan publication scheduled successfully", dto));
    }

    @PostMapping("/plans/{versionId}/cancel-schedule")
    public ResponseEntity<ApiResponse<PlanVersionDto>> cancelScheduledPublication(
            @PathVariable Long versionId,
            @RequestBody(required = false) Map<String, String> body,
            Authentication auth) {
        String reason = body != null ? body.get("reason") : "Schedule cancelled by administrator";
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        PlanVersionDto dto = publishingService.cancelScheduledPublication(versionId, reason, actor);
        return ResponseEntity.ok(ApiResponse.success("Scheduled publication cancelled", dto));
    }

    @PostMapping("/plans/{versionId}/publish-now")
    public ResponseEntity<ApiResponse<PlanVersionDto>> publishImmediately(
            @PathVariable Long versionId,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        PlanVersionDto dto = publishingService.publishImmediately(versionId, actor);
        return ResponseEntity.ok(ApiResponse.success("Plan version published immediately. Terms are active.", dto));
    }

    @PostMapping("/plans/{versionId}/deprecate")
    public ResponseEntity<ApiResponse<PlanVersionDto>> deprecateVersion(
            @PathVariable Long versionId,
            @RequestBody(required = false) Map<String, String> body,
            Authentication auth) {
        String reason = body != null ? body.get("reason") : "Deprecated by administrator";
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        PlanVersionDto dto = publishingService.deprecateVersion(versionId, reason, actor);
        return ResponseEntity.ok(ApiResponse.success("Plan version deprecated. Hidden from new checkouts.", dto));
    }

    @PostMapping("/plans/{versionId}/retire")
    public ResponseEntity<ApiResponse<PlanVersionDto>> retireVersion(
            @PathVariable Long versionId,
            @RequestBody(required = false) Map<String, String> body,
            Authentication auth) {
        String reason = body != null ? body.get("reason") : "Retired by administrator";
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        PlanVersionDto dto = publishingService.retireVersion(versionId, reason, actor);
        return ResponseEntity.ok(ApiResponse.success("Plan version retired successfully", dto));
    }

    @GetMapping("/plans/retirement-impact/{planId}")
    public ResponseEntity<ApiResponse<PlanRetirementImpactDto>> getRetirementImpact(@PathVariable Long planId) {
        PlanRetirementImpactDto impact = publishingService.previewPlanRetirementImpact(planId);
        return ResponseEntity.ok(ApiResponse.success("Plan retirement impact evaluated", impact));
    }

    @GetMapping("/configuration")
    public ResponseEntity<ApiResponse<BillingConfigurationDto>> getConfiguration() {
        BillingConfigurationDto config = publishingService.getBillingConfiguration();
        return ResponseEntity.ok(ApiResponse.success("Billing configuration retrieved", config));
    }

    @PutMapping("/configuration")
    public ResponseEntity<ApiResponse<BillingConfigurationDto>> updateConfiguration(
            @Valid @RequestBody BillingConfigurationUpdateRequest request,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        BillingConfigurationDto updated = publishingService.updateBillingConfiguration(request, actor);
        return ResponseEntity.ok(ApiResponse.success("Billing configuration updated successfully", updated));
    }

    @PostMapping("/scheduled-jobs/execute-due")
    public ResponseEntity<ApiResponse<String>> executeDueScheduledPublications() {
        publishingService.executeDueScheduledPublications();
        return ResponseEntity.ok(ApiResponse.success("Due scheduled publications executed", "COMPLETED"));
    }
}
