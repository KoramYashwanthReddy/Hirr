package com.hyrrapp.modules.support.billing.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.*;
import com.hyrrapp.modules.support.billing.service.BillingResolutionVerificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/support/billing")
@RequiredArgsConstructor
public class BillingResolutionVerificationController {

    private final BillingResolutionVerificationService verificationService;

    @PostMapping("/cases/{caseId}/resolutions/submit")
    @PreAuthorize("@supportSecurityEvaluator.canSubmitCaseResolution()")
    public ResponseEntity<CaseResolutionResponse> submitResolution(
            @PathVariable Long caseId,
            @Valid @RequestBody SubmitCaseResolutionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(verificationService.submitResolution(caseId, request, principal));
    }

    @PostMapping("/cases/{caseId}/resolutions/{verificationId}/verify")
    @PreAuthorize("@supportSecurityEvaluator.canVerifyCaseResolution()")
    public ResponseEntity<CaseResolutionResponse> verifyResolution(
            @PathVariable Long caseId,
            @PathVariable Long verificationId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(verificationService.verifyResolution(caseId, verificationId, principal));
    }

    @PostMapping("/cases/{caseId}/resolutions/{verificationId}/reverify")
    @PreAuthorize("@supportSecurityEvaluator.canRequestCaseReverification()")
    public ResponseEntity<CaseResolutionResponse> requestReverification(
            @PathVariable Long caseId,
            @PathVariable Long verificationId,
            @Valid @RequestBody RequestReverificationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(verificationService.requestReverification(caseId, verificationId, request, principal));
    }

    @PostMapping("/cases/{caseId}/reopen-after-verification")
    @PreAuthorize("@supportSecurityEvaluator.canReopenBillingCase()")
    public ResponseEntity<BillingCaseResponse> reopenCaseAfterFailedVerification(
            @PathVariable Long caseId,
            @Valid @RequestBody ReopenBillingCaseRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(verificationService.reopenCaseAfterFailedVerification(caseId, request, principal));
    }

    @GetMapping("/cases/{caseId}/verification")
    @PreAuthorize("@supportSecurityEvaluator.canViewBillingAudit()")
    public ResponseEntity<CaseResolutionResponse> getVerificationByCaseId(@PathVariable Long caseId) {
        return ResponseEntity.ok(verificationService.getVerificationByCaseId(caseId));
    }

    @GetMapping("/verifications/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canViewBillingAudit()")
    public ResponseEntity<CaseResolutionResponse> getVerificationById(@PathVariable Long id) {
        return ResponseEntity.ok(verificationService.getVerificationById(id));
    }

    @GetMapping("/verifications")
    @PreAuthorize("@supportSecurityEvaluator.canViewBillingAudit()")
    public ResponseEntity<Page<CaseResolutionResponse>> searchVerifications(
            @RequestParam(required = false) String caseCategory,
            @RequestParam(required = false) String verificationStatus,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return ResponseEntity.ok(verificationService.searchVerifications(caseCategory, verificationStatus, query, pageable));
    }
}
