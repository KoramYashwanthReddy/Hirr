package com.hyrrapp.modules.support.technical.verification.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.verification.dto.AddRegressionEvidenceRequest;
import com.hyrrapp.modules.support.technical.verification.dto.RegressionEvidenceResponse;
import com.hyrrapp.modules.support.technical.verification.dto.ReviewRegressionEvidenceRequest;
import com.hyrrapp.modules.support.technical.verification.service.RegressionEvidenceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/technical/regression-evidence")
@RequiredArgsConstructor
public class RegressionEvidenceController {

    private final RegressionEvidenceService evidenceService;

    @PostMapping("/resolution/{resolutionId}")
    @PreAuthorize("@supportSecurity.canSubmitRegressionEvidence()")
    public ResponseEntity<RegressionEvidenceResponse> addEvidence(
            @PathVariable Long resolutionId,
            @Valid @RequestBody AddRegressionEvidenceRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        RegressionEvidenceResponse response = evidenceService.addEvidence(resolutionId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/resolution/{resolutionId}")
    @PreAuthorize("@supportSecurity.canViewResolutions()")
    public ResponseEntity<List<RegressionEvidenceResponse>> getEvidenceForResolution(
            @PathVariable Long resolutionId) {
        return ResponseEntity.ok(evidenceService.getEvidenceForResolution(resolutionId));
    }

    @PostMapping("/resolution/{resolutionId}/evidence/{evidenceReference}/review")
    @PreAuthorize("@supportSecurity.canReviewRegressionEvidence()")
    public ResponseEntity<RegressionEvidenceResponse> reviewEvidence(
            @PathVariable Long resolutionId,
            @PathVariable String evidenceReference,
            @Valid @RequestBody ReviewRegressionEvidenceRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(evidenceService.reviewEvidence(resolutionId, evidenceReference, request, principal));
    }
}

