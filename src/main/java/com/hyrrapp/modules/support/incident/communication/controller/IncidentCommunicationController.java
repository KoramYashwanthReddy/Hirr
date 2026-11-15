package com.hyrrapp.modules.support.incident.communication.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.incident.communication.dto.*;
import com.hyrrapp.modules.support.incident.communication.service.IncidentCommunicationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/incident-communications")
@RequiredArgsConstructor
public class IncidentCommunicationController {

    private final IncidentCommunicationService communicationService;

    @PostMapping
    @PreAuthorize("@supportSecurityEvaluator.canDraftIncidentCommunication(principal)")
    public ResponseEntity<IncidentCommunicationResponse> createDraft(
            @Valid @RequestBody CreateCommunicationDraftRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        IncidentCommunicationResponse response = communicationService.createDraft(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canViewIncidentCommunications(principal)")
    public ResponseEntity<IncidentCommunicationResponse> getCommunicationById(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(communicationService.getCommunicationById(id, principal));
    }

    @GetMapping("/reference/{reference}")
    @PreAuthorize("@supportSecurityEvaluator.canViewIncidentCommunications(principal)")
    public ResponseEntity<IncidentCommunicationResponse> getCommunicationByReference(
            @PathVariable String reference,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(communicationService.getCommunicationByReference(reference, principal));
    }

    @GetMapping
    @PreAuthorize("@supportSecurityEvaluator.canViewIncidentCommunications(principal)")
    public ResponseEntity<Page<IncidentCommunicationResponse>> searchCommunications(
            @RequestParam(required = false) Long incidentId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String visibility,
            @RequestParam(required = false) String authorId,
            @RequestParam(required = false) String query,
            @PageableDefault(size = 20) Pageable pageable,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(communicationService.searchCommunications(
                incidentId, status, type, visibility, authorId, query, pageable, principal));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canDraftIncidentCommunication(principal)")
    public ResponseEntity<IncidentCommunicationResponse> updateDraft(
            @PathVariable Long id,
            @Valid @RequestBody UpdateCommunicationDraftRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(communicationService.updateDraft(id, request, principal));
    }

    @PostMapping("/{id}/submit-approval")
    @PreAuthorize("@supportSecurityEvaluator.canDraftIncidentCommunication(principal)")
    public ResponseEntity<IncidentCommunicationResponse> submitForApproval(
            @PathVariable Long id,
            @RequestBody(required = false) SubmitForApprovalRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(communicationService.submitForApproval(id, request, principal));
    }

    @PostMapping("/{id}/approval")
    @PreAuthorize("@supportSecurityEvaluator.canApproveIncidentCommunication(principal)")
    public ResponseEntity<IncidentCommunicationResponse> reviewApproval(
            @PathVariable Long id,
            @Valid @RequestBody ReviewApprovalRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(communicationService.reviewApproval(id, request, principal));
    }

    @PostMapping("/{id}/publication")
    @PreAuthorize("@supportSecurityEvaluator.canPublishIncidentCommunication(principal)")
    public ResponseEntity<IncidentCommunicationResponse> publishCommunication(
            @PathVariable Long id,
            @RequestBody(required = false) PublishCommunicationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(communicationService.publishCommunication(id, request, principal));
    }

    @PostMapping("/{id}/withdrawal")
    @PreAuthorize("@supportSecurityEvaluator.canWithdrawIncidentCommunication(principal)")
    public ResponseEntity<IncidentCommunicationResponse> withdrawCommunication(
            @PathVariable Long id,
            @Valid @RequestBody WithdrawCommunicationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(communicationService.withdrawCommunication(id, request, principal));
    }

    @PostMapping("/{id}/correction")
    @PreAuthorize("@supportSecurityEvaluator.canDraftIncidentCommunication(principal)")
    public ResponseEntity<IncidentCommunicationResponse> correctCommunication(
            @PathVariable Long id,
            @Valid @RequestBody CorrectCommunicationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(communicationService.correctCommunication(id, request, principal));
    }

    @GetMapping("/{id}/versions")
    @PreAuthorize("@supportSecurityEvaluator.canViewIncidentCommunications(principal)")
    public ResponseEntity<List<IncidentCommunicationVersionResponse>> getVersions(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(communicationService.getCommunicationVersions(id, principal));
    }

    @GetMapping("/{id}/approvals")
    @PreAuthorize("@supportSecurityEvaluator.canViewIncidentCommunications(principal)")
    public ResponseEntity<List<IncidentCommunicationApprovalResponse>> getApprovals(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(communicationService.getCommunicationApprovals(id, principal));
    }

    @GetMapping("/{id}/delivery-records")
    @PreAuthorize("@supportSecurityEvaluator.canViewIncidentCommunications(principal)")
    public ResponseEntity<List<IncidentCommunicationDeliveryRecordResponse>> getDeliveryRecords(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(communicationService.getDeliveryRecords(id, principal));
    }

    @GetMapping("/metrics")
    @PreAuthorize("@supportSecurityEvaluator.canViewIncidentCommunications(principal)")
    public ResponseEntity<IncidentCommunicationsWorkspaceMetricsResponse> getMetrics(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(communicationService.getWorkspaceMetrics(principal));
    }
}

