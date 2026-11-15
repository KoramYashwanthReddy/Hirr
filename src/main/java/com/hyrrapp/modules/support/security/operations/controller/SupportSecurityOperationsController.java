package com.hyrrapp.modules.support.security.operations.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.security.operations.dto.*;
import com.hyrrapp.modules.support.security.operations.service.SupportAccessReviewService;
import com.hyrrapp.modules.support.security.operations.service.SupportComplianceEvidenceService;
import com.hyrrapp.modules.support.security.operations.service.SupportSecurityIncidentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Production REST API Controller for Module 105:
 * Security Incident Response, Access Reviews & Compliance Evidence Management.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/support/security-operations")
@RequiredArgsConstructor
public class SupportSecurityOperationsController {

    private final SupportSecurityIncidentService incidentService;
    private final SupportAccessReviewService accessReviewService;
    private final SupportComplianceEvidenceService evidenceService;

    @GetMapping("/catalog")
    public ResponseEntity<SecurityOperationsCatalogDto> getCatalog() {
        return ResponseEntity.ok(incidentService.getCatalog());
    }

    // =========================================================================
    // Security Incident Response
    // =========================================================================

    @GetMapping("/incidents")
    @PreAuthorize("@supportSecurity.canViewSecurityOperations()")
    public ResponseEntity<List<SecurityIncidentDto>> searchIncidents(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) String query,
            @AuthenticationPrincipal UserPrincipal principal) {
        SearchIncidentsRequest request = SearchIncidentsRequest.builder()
                .status(status)
                .severity(severity)
                .category(category)
                .companyId(companyId)
                .query(query)
                .build();
        return ResponseEntity.ok(incidentService.searchIncidents(request, principal));
    }

    @PostMapping("/incidents")
    @PreAuthorize("@supportSecurity.canManageSecurityIncidents()")
    public ResponseEntity<SecurityIncidentDto> createIncident(
            @Valid @RequestBody CreateSecurityIncidentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        SecurityIncidentDto created = incidentService.createIncident(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/incidents/{reference}")
    @PreAuthorize("@supportSecurity.canViewSecurityOperations()")
    public ResponseEntity<IncidentDetailDto> getIncidentDetail(
            @PathVariable String reference,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(incidentService.getIncidentDetail(reference, principal));
    }

    @PostMapping("/incidents/{reference}/transition")
    @PreAuthorize("@supportSecurity.canManageSecurityIncidents()")
    public ResponseEntity<SecurityIncidentDto> transitionStatus(
            @PathVariable String reference,
            @Valid @RequestBody TransitionIncidentStatusRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(incidentService.transitionStatus(reference, request, principal));
    }

    @PostMapping("/incidents/{reference}/notes")
    @PreAuthorize("@supportSecurity.canManageSecurityIncidents()")
    public ResponseEntity<IncidentNoteDto> addNote(
            @PathVariable String reference,
            @Valid @RequestBody AddIncidentNoteRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        IncidentNoteDto note = incidentService.addNote(reference, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(note);
    }

    @PostMapping("/incidents/{reference}/actions")
    @PreAuthorize("@supportSecurity.canManageSecurityIncidents()")
    public ResponseEntity<IncidentActionDto> recordAction(
            @PathVariable String reference,
            @Valid @RequestBody RecordIncidentActionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        IncidentActionDto action = incidentService.recordAction(reference, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(action);
    }

    // =========================================================================
    // Access Reviews
    // =========================================================================

    @GetMapping("/access-reviews/campaigns")
    @PreAuthorize("@supportSecurity.canViewSecurityOperations()")
    public ResponseEntity<List<AccessReviewCampaignDto>> listCampaigns(
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(accessReviewService.listCampaigns(companyId, principal));
    }

    @PostMapping("/access-reviews/campaigns")
    @PreAuthorize("@supportSecurity.canManageAccessReviews()")
    public ResponseEntity<AccessReviewCampaignDto> createCampaign(
            @Valid @RequestBody CreateReviewCampaignRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        AccessReviewCampaignDto campaign = accessReviewService.createCampaign(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(campaign);
    }

    @GetMapping("/access-reviews/campaigns/{campaignId}/items")
    @PreAuthorize("@supportSecurity.canViewSecurityOperations()")
    public ResponseEntity<List<AccessReviewItemDto>> listCampaignItems(
            @PathVariable String campaignId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(accessReviewService.listCampaignItems(campaignId, principal));
    }

    @GetMapping("/access-reviews/campaigns/{campaignId}/progress")
    @PreAuthorize("@supportSecurity.canViewSecurityOperations()")
    public ResponseEntity<CampaignProgressSummaryDto> getCampaignProgress(@PathVariable String campaignId) {
        return ResponseEntity.ok(accessReviewService.getCampaignProgress(campaignId));
    }

    @PostMapping("/access-reviews/items/{itemId}/decision")
    @PreAuthorize("@supportSecurity.canViewSecurityOperations()")
    public ResponseEntity<AccessReviewItemDto> submitDecision(
            @PathVariable String itemId,
            @Valid @RequestBody SubmitReviewDecisionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(accessReviewService.submitDecision(itemId, request, principal));
    }

    // =========================================================================
    // Compliance Evidence Management
    // =========================================================================

    @GetMapping("/evidence")
    @PreAuthorize("@supportSecurity.canViewSecurityOperations()")
    public ResponseEntity<List<ComplianceEvidenceDto>> listEvidence(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) String controlId,
            @RequestParam(required = false) String category) {
        return ResponseEntity.ok(evidenceService.listEvidence(companyId, controlId, category));
    }

    @PostMapping("/evidence")
    @PreAuthorize("@supportSecurity.canManageComplianceEvidence()")
    public ResponseEntity<ComplianceEvidenceDto> registerEvidence(
            @Valid @RequestBody RegisterEvidenceRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        ComplianceEvidenceDto evidence = evidenceService.registerEvidence(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(evidence);
    }

    @PostMapping("/evidence/{evidenceId}/verify")
    @PreAuthorize("@supportSecurity.canVerifyComplianceEvidence()")
    public ResponseEntity<VerifyEvidenceResultDto> verifyEvidenceIntegrity(
            @PathVariable String evidenceId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(evidenceService.verifyEvidenceIntegrity(evidenceId, principal));
    }

    @PostMapping("/evidence/{evidenceId}/review")
    @PreAuthorize("@supportSecurity.canManageComplianceEvidence()")
    public ResponseEntity<ComplianceEvidenceDto> reviewEvidence(
            @PathVariable String evidenceId,
            @Valid @RequestBody ReviewEvidenceRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(evidenceService.reviewEvidence(evidenceId, request, principal));
    }

    @GetMapping("/evidence/export")
    @PreAuthorize("@supportSecurity.canViewSecurityOperations()")
    public ResponseEntity<byte[]> exportEvidenceCsv(
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal principal) {
        byte[] csvBytes = evidenceService.exportEvidenceCsv(companyId, principal);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"compliance-evidence-export.csv\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csvBytes);
    }
}

