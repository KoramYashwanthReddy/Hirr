package com.hyrrapp.modules.resumeintelligence.comparison.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.comparison.dto.ResumeVersionComparisonRequest;
import com.hyrrapp.modules.resumeintelligence.comparison.dto.ResumeVersionComparisonResultDto;
import com.hyrrapp.modules.resumeintelligence.comparison.service.ResumeVersionComparisonService;
import com.hyrrapp.modules.resumeintelligence.versioning.dto.ResumeVersionDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping({"/api/v1/candidates/me/resume-intelligence", "/api/candidates/me/resume-intelligence"})
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class ResumeVersionComparisonController {

    private final ResumeVersionComparisonService comparisonService;

    @GetMapping("/resumes/{documentId}/versions")
    public ResponseEntity<ApiResponse<List<ResumeVersionDto>>> getResumeVersions(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long documentId) {
        log.info("Candidate {} requesting version history for resume document {}", principal.getId(), documentId);
        List<ResumeVersionDto> versions = comparisonService.listEligibleVersions(principal, documentId);
        return ResponseEntity.ok(ApiResponse.success("Resume versions retrieved successfully", versions));
    }

    @PostMapping("/resumes/{documentId}/compare")
    public ResponseEntity<ApiResponse<ResumeVersionComparisonResultDto>> compareVersionsPost(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long documentId,
            @Valid @RequestBody ResumeVersionComparisonRequest request) {
        log.info("Candidate {} comparing resume document {} versions v{} -> v{}",
                principal.getId(), documentId, request.getBaselineVersionNumber(), request.getComparisonVersionNumber());
        ResumeVersionComparisonResultDto result = comparisonService.compareVersions(
                principal, documentId, request.getBaselineVersionNumber(), request.getComparisonVersionNumber());
        return ResponseEntity.ok(ApiResponse.success("Resume version comparison completed successfully", result));
    }

    @GetMapping("/resumes/{documentId}/compare")
    public ResponseEntity<ApiResponse<ResumeVersionComparisonResultDto>> compareVersionsGet(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long documentId,
            @RequestParam(name = "baselineVersion") Integer baselineVersion,
            @RequestParam(name = "comparisonVersion") Integer comparisonVersion) {
        log.info("Candidate {} comparing resume document {} via GET v{} -> v{}",
                principal.getId(), documentId, baselineVersion, comparisonVersion);
        ResumeVersionComparisonResultDto result = comparisonService.compareVersions(
                principal, documentId, baselineVersion, comparisonVersion);
        return ResponseEntity.ok(ApiResponse.success("Resume version comparison completed successfully", result));
    }
}

