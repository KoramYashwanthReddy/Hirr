package com.hyrrapp.modules.support.trustsafety.appeals.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.trustsafety.appeals.dto.*;
import com.hyrrapp.modules.support.trustsafety.appeals.service.TrustSafetyAppealService;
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
@RequestMapping("/api/v1/support/trust-safety/appeals")
@RequiredArgsConstructor
public class TrustSafetyAppealController {

    private final TrustSafetyAppealService appealService;

    @PostMapping
    @PreAuthorize("@supportSecurityEvaluator.canSubmitAppeal()")
    public ResponseEntity<ApiResponse<AppealResponse>> submitAppeal(
            @Valid @RequestBody SubmitAppealRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        AppealResponse response = appealService.submitAppeal(request, principal);
        return ResponseEntity.ok(ApiResponse.success("Appeal submitted successfully", response));
    }

    @GetMapping("/mine")
    public ResponseEntity<ApiResponse<Page<UserVisibleAppealResponse>>> getMyAppeals(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal UserPrincipal principal) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<UserVisibleAppealResponse> result = appealService.getMyAppeals(principal, pageable);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/{appealId}")
    public ResponseEntity<ApiResponse<AppealResponse>> getAppealById(
            @PathVariable Long appealId,
            @AuthenticationPrincipal UserPrincipal principal) {
        AppealResponse response = appealService.getAppealById(appealId, principal);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/{appealId}/public")
    public ResponseEntity<ApiResponse<UserVisibleAppealResponse>> getMyAppealDetail(
            @PathVariable Long appealId,
            @AuthenticationPrincipal UserPrincipal principal) {
        UserVisibleAppealResponse response = appealService.getMyAppealDetail(appealId, principal);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PostMapping("/{appealId}/withdraw")
    public ResponseEntity<ApiResponse<AppealResponse>> withdrawAppeal(
            @PathVariable Long appealId,
            @Valid @RequestBody WithdrawAppealRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        AppealResponse response = appealService.withdrawAppeal(appealId, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Appeal withdrawn successfully", response));
    }

    @PostMapping("/{appealId}/respond-info")
    public ResponseEntity<ApiResponse<AppealResponse>> respondToInformationRequest(
            @PathVariable Long appealId,
            @Valid @RequestBody RespondAdditionalAppealInfoRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        AppealResponse response = appealService.respondToInformationRequest(appealId, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Information submitted to appeal review", response));
    }
}

