package com.hyrrapp.modules.support.trustsafety.evidence.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.trustsafety.evidence.dto.IntegrityVerificationResultResponse;
import com.hyrrapp.modules.support.trustsafety.evidence.dto.VerifyIntegrityRequest;
import com.hyrrapp.modules.support.trustsafety.evidence.service.EvidenceIntegrityService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/trust-safety/evidence-integrity")
@RequiredArgsConstructor
public class EvidenceIntegrityController {

    private final EvidenceIntegrityService integrityService;

    @PostMapping("/{evidenceId}/verify")
    @PreAuthorize("@supportSecurityEvaluator.canVerifyEvidenceIntegrity()")
    public ResponseEntity<ApiResponse<IntegrityVerificationResultResponse>> verifyIntegrity(
            @PathVariable Long evidenceId,
            @RequestBody(required = false) VerifyIntegrityRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        IntegrityVerificationResultResponse result = integrityService.verifyEvidenceIntegrity(evidenceId, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Evidence integrity verification completed", result));
    }

    @GetMapping("/{evidenceId}/history")
    public ResponseEntity<ApiResponse<List<IntegrityVerificationResultResponse>>> getIntegrityHistory(
            @PathVariable Long evidenceId,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<IntegrityVerificationResultResponse> history = integrityService.getIntegrityHistory(evidenceId, principal);
        return ResponseEntity.ok(ApiResponse.success(history));
    }
}

