package com.hyrrapp.modules.support.trustsafety.appeals.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.trustsafety.appeals.dto.*;
import com.hyrrapp.modules.support.trustsafety.appeals.service.TrustSafetyAppealReviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/support/trust-safety/appeal-review")
@RequiredArgsConstructor
public class TrustSafetyAppealReviewController {

    private final TrustSafetyAppealReviewService reviewService;

    @GetMapping("/queue")
    @PreAuthorize("@supportSecurityEvaluator.canViewAppealQueue()")
    public ResponseEntity<ApiResponse<Page<AppealResponse>>> getAppealsQueue(
            @RequestParam(required = false, defaultValue = "ALL") String status,
            @RequestParam(required = false, defaultValue = "ALL") String category,
            @RequestParam(required = false) String reviewerId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<AppealResponse> result = reviewService.getAppealsQueue(status, category, reviewerId, pageable);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping("/{appealId}/assign")
    @PreAuthorize("@supportSecurityEvaluator.canAssignAppeal()")
    public ResponseEntity<ApiResponse<AppealResponse>> assignReviewer(
            @PathVariable Long appealId,
            @Valid @RequestBody AssignReviewerRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        AppealResponse response = reviewService.assignReviewer(appealId, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Reviewer assigned successfully", response));
    }

    @PostMapping("/{appealId}/declare-conflict")
    @PreAuthorize("@supportSecurityEvaluator.canDeclareAppealConflict()")
    public ResponseEntity<ApiResponse<ConflictDeclarationResponse>> declareConflict(
            @PathVariable Long appealId,
            @Valid @RequestBody DeclareConflictRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        ConflictDeclarationResponse response = reviewService.declareConflict(appealId, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Conflict of interest recorded; appeal unassigned", response));
    }

    @PostMapping("/{appealId}/request-info")
    public ResponseEntity<ApiResponse<AppealResponse>> requestAdditionalInformation(
            @PathVariable Long appealId,
            @Valid @RequestBody RequestAdditionalAppealInfoRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        AppealResponse response = reviewService.requestAdditionalInformation(appealId, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Additional information requested from appellant", response));
    }

    @PostMapping("/{appealId}/decide")
    public ResponseEntity<ApiResponse<AppealResponse>> decideAppeal(
            @PathVariable Long appealId,
            @Valid @RequestBody DecideAppealRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        AppealResponse response = reviewService.decideAppeal(appealId, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Appeal decision recorded successfully", response));
    }

    @PostMapping("/{appealId}/execute-follow-up")
    @PreAuthorize("@supportSecurityEvaluator.canExecuteAppealFollowUp()")
    public ResponseEntity<ApiResponse<AppealResponse>> executeAppealFollowUp(
            @PathVariable Long appealId,
            @RequestBody(required = false) ExecuteAppealFollowUpRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        AppealResponse response = reviewService.executeAppealFollowUp(appealId, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Appeal follow-up execution completed", response));
    }
}

