package com.hyrrapp.modules.recruitment.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recruitment.dto.PreHireEvidenceSubmissionDto;
import com.hyrrapp.modules.recruitment.dto.PreHireEvidenceSubmissionRequest;
import com.hyrrapp.modules.recruitment.dto.PreHireWorkflowDto;
import com.hyrrapp.modules.recruitment.service.PreHireVerificationAndConfirmationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/candidate/pre-hire", "/api/v1/candidate/pre-hire"})
@PreAuthorize("isAuthenticated()")
@RequiredArgsConstructor
public class CandidatePreHireController {

    private final PreHireVerificationAndConfirmationService preHireService;

    @GetMapping("/my-workflow")
    public ResponseEntity<ApiResponse<PreHireWorkflowDto>> getMyWorkflow(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        PreHireWorkflowDto response = preHireService.getCandidateWorkflow(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Pre-hire onboarding workflow retrieved", response));
    }

    @PostMapping("/cases/{caseId}/submit-evidence")
    public ResponseEntity<ApiResponse<PreHireEvidenceSubmissionDto>> submitEvidence(
            @PathVariable Long caseId,
            @RequestBody(required = false) PreHireEvidenceSubmissionRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        PreHireEvidenceSubmissionDto response = preHireService.submitEvidence(caseId, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Evidence submitted successfully for verification case", response));
    }

    @GetMapping("/cases/{caseId}/evidence")
    public ResponseEntity<ApiResponse<List<PreHireEvidenceSubmissionDto>>> getCaseEvidenceSubmissions(
            @PathVariable Long caseId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<PreHireEvidenceSubmissionDto> response = preHireService.getCaseEvidenceSubmissions(caseId, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Evidence submissions retrieved", response));
    }
}

