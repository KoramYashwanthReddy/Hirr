package com.hyrrapp.modules.integration.versioning.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.versioning.dto.ChangeApprovalDto;
import com.hyrrapp.modules.integration.versioning.dto.ReviewDecisionRequest;
import com.hyrrapp.modules.integration.versioning.dto.SubmitChangeReviewRequest;
import com.hyrrapp.modules.integration.versioning.service.IntegrationChangeApprovalService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/integrations/environments/{envId}/changes")
@RequiredArgsConstructor
public class IntegrationChangeApprovalController {

    private final IntegrationChangeApprovalService approvalService;

    @PostMapping("/{configId}/submit-review")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ChangeApprovalDto> submitForReview(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long envId,
            @PathVariable Long configId,
            @RequestBody(required = false) SubmitChangeReviewRequest request
    ) {
        return ResponseEntity.ok(approvalService.submitForReview(principal, envId, configId, request));
    }

    @PostMapping("/{configId}/decision")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ChangeApprovalDto> reviewDecision(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long envId,
            @PathVariable Long configId,
            @Valid @RequestBody ReviewDecisionRequest request
    ) {
        return ResponseEntity.ok(approvalService.reviewDecision(principal, envId, configId, request));
    }

    @GetMapping("/pending")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<List<ChangeApprovalDto>> listPendingReviews(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long envId
    ) {
        return ResponseEntity.ok(approvalService.listPendingReviews(principal, envId));
    }

    @GetMapping("/{configId}/history")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'USER')")
    public ResponseEntity<List<ChangeApprovalDto>> getApprovalHistory(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long envId,
            @PathVariable Long configId
    ) {
        return ResponseEntity.ok(approvalService.getApprovalHistory(principal, envId, configId));
    }
}
