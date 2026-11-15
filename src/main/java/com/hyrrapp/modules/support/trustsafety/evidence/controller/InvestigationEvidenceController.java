package com.hyrrapp.modules.support.trustsafety.evidence.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.trustsafety.evidence.dto.*;
import com.hyrrapp.modules.support.trustsafety.evidence.service.InvestigationEvidenceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/trust-safety/evidence")
@RequiredArgsConstructor
public class InvestigationEvidenceController {

    private final InvestigationEvidenceService evidenceService;

    @PostMapping("/investigations/{investigationId}")
    @PreAuthorize("@supportSecurityEvaluator.canRegisterEvidence()")
    public ResponseEntity<ApiResponse<EvidenceItemResponse>> registerEvidence(
            @PathVariable Long investigationId,
            @Valid @RequestBody RegisterEvidenceRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        EvidenceItemResponse response = evidenceService.registerEvidence(investigationId, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Evidence item registered successfully", response));
    }

    @GetMapping("/investigations/{investigationId}")
    public ResponseEntity<ApiResponse<List<EvidenceItemResponse>>> getEvidenceByInvestigation(
            @PathVariable Long investigationId,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<EvidenceItemResponse> list = evidenceService.getEvidenceByInvestigationId(investigationId, principal);
        return ResponseEntity.ok(ApiResponse.success(list));
    }

    @GetMapping("/{evidenceId}")
    public ResponseEntity<ApiResponse<EvidenceItemResponse>> getEvidenceById(
            @PathVariable Long evidenceId,
            @AuthenticationPrincipal UserPrincipal principal) {
        EvidenceItemResponse response = evidenceService.getEvidenceById(evidenceId, principal);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PatchMapping("/{evidenceId}")
    @PreAuthorize("@supportSecurityEvaluator.canUpdateEvidence(#evidenceId)")
    public ResponseEntity<ApiResponse<EvidenceItemResponse>> updateMetadata(
            @PathVariable Long evidenceId,
            @Valid @RequestBody UpdateEvidenceMetadataRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        EvidenceItemResponse response = evidenceService.updateEvidenceMetadata(evidenceId, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Evidence metadata updated successfully", response));
    }

    @PatchMapping("/{evidenceId}/sensitivity")
    @PreAuthorize("@supportSecurityEvaluator.canChangeEvidenceSensitivity()")
    public ResponseEntity<ApiResponse<EvidenceItemResponse>> changeSensitivity(
            @PathVariable Long evidenceId,
            @Valid @RequestBody ChangeSensitivityRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        EvidenceItemResponse response = evidenceService.changeSensitivity(evidenceId, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Evidence sensitivity classification updated", response));
    }

    @GetMapping("/{evidenceId}/history")
    public ResponseEntity<ApiResponse<List<EvidenceHandlingHistoryResponse>>> getEvidenceHistory(
            @PathVariable Long evidenceId,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<EvidenceHandlingHistoryResponse> history = evidenceService.getEvidenceHistory(evidenceId, principal);
        return ResponseEntity.ok(ApiResponse.success(history));
    }

    @GetMapping("/{evidenceId}/download")
    public ResponseEntity<byte[]> downloadEvidence(
            @PathVariable Long evidenceId,
            @AuthenticationPrincipal UserPrincipal principal) {
        EvidenceItemResponse meta = evidenceService.getEvidenceById(evidenceId, principal);
        byte[] data = evidenceService.retrieveEvidenceContent(evidenceId, principal);

        String filename = meta.getOriginalFilename() != null ? meta.getOriginalFilename() : (meta.getEvidenceReference() + ".bin");
        String mediaType = meta.getMediaType() != null ? meta.getMediaType() : "application/octet-stream";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType(mediaType))
                .body(data);
    }

    @GetMapping("/dashboard-stats")
    public ResponseEntity<ApiResponse<EvidenceDashboardStatsDto>> getDashboardStats(
            @AuthenticationPrincipal UserPrincipal principal) {
        EvidenceDashboardStatsDto stats = evidenceService.getDashboardStats(principal);
        return ResponseEntity.ok(ApiResponse.success(stats));
    }
}

