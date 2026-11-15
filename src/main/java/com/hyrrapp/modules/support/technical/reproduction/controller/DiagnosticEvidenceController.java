package com.hyrrapp.modules.support.technical.reproduction.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.reproduction.dto.EvidenceDetailDto;
import com.hyrrapp.modules.support.technical.reproduction.dto.UpdateEvidenceMetadataRequest;
import com.hyrrapp.modules.support.technical.reproduction.dto.UploadEvidenceRequest;
import com.hyrrapp.modules.support.technical.reproduction.service.DiagnosticEvidenceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/technical/evidence")
@RequiredArgsConstructor
public class DiagnosticEvidenceController {

    private final DiagnosticEvidenceService evidenceService;

    @PostMapping
    @PreAuthorize("@supportSecurityEvaluator.canManageDiagnosticEvidence()")
    public ResponseEntity<EvidenceDetailDto> uploadEvidence(
            @Valid @RequestBody UploadEvidenceRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        EvidenceDetailDto result = evidenceService.uploadEvidence(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    @GetMapping("/{evidenceId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewDiagnosticEvidence()")
    public ResponseEntity<EvidenceDetailDto> getEvidenceById(@PathVariable String evidenceId) {
        return ResponseEntity.ok(evidenceService.getEvidenceById(evidenceId));
    }

    @GetMapping("/case/{caseId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewDiagnosticEvidence()")
    public ResponseEntity<List<EvidenceDetailDto>> getEvidenceForCase(
            @PathVariable String caseId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(evidenceService.getEvidenceForCase(caseId, principal));
    }

    @GetMapping("/report/{reportId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewDiagnosticEvidence()")
    public ResponseEntity<List<EvidenceDetailDto>> getEvidenceForReport(
            @PathVariable String reportId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(evidenceService.getEvidenceForReport(reportId, principal));
    }

    @PutMapping("/{evidenceId}/metadata")
    @PreAuthorize("@supportSecurityEvaluator.canManageDiagnosticEvidence()")
    public ResponseEntity<EvidenceDetailDto> updateEvidenceMetadata(
            @PathVariable String evidenceId,
            @RequestBody UpdateEvidenceMetadataRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(evidenceService.updateEvidenceMetadata(evidenceId, request, principal));
    }

    @PostMapping("/{evidenceId}/review")
    @PreAuthorize("@supportSecurityEvaluator.canManageDiagnosticEvidence()")
    public ResponseEntity<EvidenceDetailDto> reviewEvidence(
            @PathVariable String evidenceId,
            @RequestBody(required = false) Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal principal) {
        String verificationStatus = body != null ? body.get("verificationStatus") : "VERIFIED";
        return ResponseEntity.ok(evidenceService.reviewEvidence(evidenceId, verificationStatus, principal));
    }

    @PostMapping("/{evidenceId}/restrict")
    @PreAuthorize("@supportSecurityEvaluator.canManageDiagnosticEvidence()")
    public ResponseEntity<EvidenceDetailDto> restrictEvidence(
            @PathVariable String evidenceId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(evidenceService.restrictEvidence(evidenceId, principal));
    }
}
