package com.hyrrapp.modules.superadmin.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.ActiveWorkflowCaseDto;
import com.hyrrapp.modules.company.dto.StageExecutionDto;
import com.hyrrapp.modules.company.dto.StageReviewDecisionRequest;
import com.hyrrapp.modules.company.service.VerificationStateMachineService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * Platform-admin verification workflow review endpoints under system-roles namespaces
 * so platform reviewers can inspect and review verification cases without tenant-membership bypasses.
 */
@RestController
@RequestMapping({
        "/api/v1/system-roles/verifications",
        "/api/system-admin/verifications",
        "/api/v1/system-admin/verifications",
        "/api/super-admin/verifications"
})
@RequiredArgsConstructor
public class SuperAdminVerificationWorkflowController {

    private final VerificationStateMachineService verificationStateMachineService;

    @GetMapping("/{companyId}/workflow")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN', 'COMPLIANCE_ADMIN', 'MODERATOR')")
    public ResponseEntity<ApiResponse<ActiveWorkflowCaseDto>> getVerificationWorkflow(
            @PathVariable Long companyId,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        String actor = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "system-admin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success(
                "Verification workflow retrieved",
                verificationStateMachineService.getActiveWorkflowForCompany(companyId, actor)));
    }

    @PostMapping("/cases/{caseId}/stages/{stageKey}/review")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN', 'COMPLIANCE_ADMIN', 'MODERATOR') and @verificationSecurity.canReviewCase(#caseId)")
    public ResponseEntity<ApiResponse<StageExecutionDto>> reviewVerificationWorkflowStage(
            @PathVariable Long caseId,
            @PathVariable String stageKey,
            @Valid @RequestBody StageReviewDecisionRequest decision,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        String actor = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "system-admin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success(
                "Stage review recorded successfully",
                verificationStateMachineService.reviewStage(caseId, stageKey, decision, actor)));
    }
}
