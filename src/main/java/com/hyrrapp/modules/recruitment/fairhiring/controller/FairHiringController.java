package com.hyrrapp.modules.recruitment.fairhiring.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recruitment.fairhiring.dto.*;
import com.hyrrapp.modules.recruitment.fairhiring.service.FairHiringService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/recruiter/fair-hiring")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'ADMIN')")
public class FairHiringController {

    private final FairHiringService fairHiringService;

    @GetMapping("/jobs/{jobId}/config")
    public ResponseEntity<ApiResponse<FairHiringConfigDto>> getJobConfig(
            @PathVariable Long jobId,
            @AuthenticationPrincipal UserPrincipal principal) {
        FairHiringConfigDto config = fairHiringService.getConfigForJob(jobId, principal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Fair Hiring configuration retrieved successfully", config));
    }

    @PutMapping("/jobs/{jobId}/config")
    public ResponseEntity<ApiResponse<FairHiringConfigDto>> updateJobConfig(
            @PathVariable Long jobId,
            @Valid @RequestBody UpdateFairHiringConfigRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        FairHiringConfigDto updated = fairHiringService.saveOrUpdateConfig(jobId, request, principal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Fair Hiring configuration updated successfully", updated));
    }

    @PostMapping("/applications/{applicationId}/reveal")
    public ResponseEntity<ApiResponse<FairHiringRevealEventDto>> revealCandidate(
            @PathVariable Long applicationId,
            @Valid @RequestBody RevealCandidateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        FairHiringRevealEventDto event = fairHiringService.revealCandidateDetails(applicationId, request, principal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Candidate information revealed successfully", event));
    }

    @GetMapping("/applications/{applicationId}/reveal-history")
    public ResponseEntity<ApiResponse<List<FairHiringRevealEventDto>>> getRevealHistory(
            @PathVariable Long applicationId,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<FairHiringRevealEventDto> history = fairHiringService.getRevealHistory(applicationId, principal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Reveal history retrieved successfully", history));
    }

    @GetMapping("/applications/{applicationId}/status")
    public ResponseEntity<ApiResponse<FairHiringStatusDto>> getFairHiringStatus(
            @PathVariable Long applicationId,
            @AuthenticationPrincipal UserPrincipal principal) {
        FairHiringStatusDto status = fairHiringService.getFairHiringStatus(applicationId, principal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Fair Hiring application status retrieved successfully", status));
    }

    @GetMapping("/jobs/{jobId}/audit-logs")
    public ResponseEntity<ApiResponse<List<FairHiringAuditLogDto>>> getJobAuditLogs(
            @PathVariable Long jobId,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<FairHiringAuditLogDto> logs = fairHiringService.getAuditLogs(jobId, null, principal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Fair Hiring audit logs retrieved successfully", logs));
    }
}
