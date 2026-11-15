package com.hyrrapp.modules.support.incident.escalation.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.incident.escalation.dto.*;
import com.hyrrapp.modules.support.incident.escalation.service.EscalationManagementService;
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
@RequestMapping("/api/v1/support/escalations")
@RequiredArgsConstructor
public class SupportEscalationController {

    private final EscalationManagementService escalationService;

    @PostMapping
    @PreAuthorize("@supportSecurityEvaluator.canCreateEscalation(principal)")
    public ResponseEntity<SupportEscalationResponse> createEscalation(
            @Valid @RequestBody CreateEscalationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        SupportEscalationResponse response = escalationService.createEscalation(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canViewEscalations(principal)")
    public ResponseEntity<SupportEscalationResponse> getEscalationById(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(escalationService.getEscalationById(id, principal));
    }

    @GetMapping("/reference/{reference}")
    @PreAuthorize("@supportSecurityEvaluator.canViewEscalations(principal)")
    public ResponseEntity<SupportEscalationResponse> getEscalationByReference(
            @PathVariable String reference,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(escalationService.getEscalationByReference(reference, principal));
    }

    @GetMapping
    @PreAuthorize("@supportSecurityEvaluator.canViewEscalations(principal)")
    public ResponseEntity<Page<SupportEscalationResponse>> searchEscalations(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String ownerId,
            @RequestParam(required = false) Boolean isBreached,
            @RequestParam(required = false) Boolean incidentLinked,
            @RequestParam(required = false) String query,
            @PageableDefault(size = 20) Pageable pageable,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(escalationService.searchEscalations(
                status, priority, category, ownerId, isBreached, incidentLinked, query, pageable, principal));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canUpdateEscalation(principal)")
    public ResponseEntity<SupportEscalationResponse> updateEscalation(
            @PathVariable Long id,
            @Valid @RequestBody UpdateEscalationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(escalationService.updateEscalation(id, request, principal));
    }

    @PostMapping("/{id}/acceptance")
    @PreAuthorize("@supportSecurityEvaluator.canUpdateEscalation(principal)")
    public ResponseEntity<SupportEscalationResponse> acceptOrRejectEscalation(
            @PathVariable Long id,
            @Valid @RequestBody AcceptRejectEscalationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(escalationService.acceptOrRejectEscalation(id, request, principal));
    }

    @PostMapping("/{id}/assignment")
    @PreAuthorize("@supportSecurityEvaluator.canTransferEscalation(principal)")
    public ResponseEntity<SupportEscalationResponse> assignOwner(
            @PathVariable Long id,
            @Valid @RequestBody AssignEscalationOwnerRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(escalationService.assignOwner(id, request, principal));
    }

    @PostMapping("/{id}/acknowledgement")
    @PreAuthorize("@supportSecurityEvaluator.canAcknowledgeEscalation(principal)")
    public ResponseEntity<SupportEscalationResponse> acknowledgeEscalation(
            @PathVariable Long id,
            @RequestBody(required = false) AcknowledgeEscalationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(escalationService.acknowledgeEscalation(id, request, principal));
    }

    @PostMapping("/{id}/transfer")
    @PreAuthorize("@supportSecurityEvaluator.canTransferEscalation(principal)")
    public ResponseEntity<SupportEscalationResponse> transferOwner(
            @PathVariable Long id,
            @Valid @RequestBody TransferEscalationOwnerRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(escalationService.transferOwner(id, request, principal));
    }

    @PutMapping("/{id}/priority")
    @PreAuthorize("@supportSecurityEvaluator.canUpdateEscalation(principal)")
    public ResponseEntity<SupportEscalationResponse> updatePriority(
            @PathVariable Long id,
            @Valid @RequestBody UpdateEscalationPriorityRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(escalationService.updatePriority(id, request, principal));
    }

    @PostMapping("/{id}/sla-pause")
    @PreAuthorize("@supportSecurityEvaluator.canUpdateEscalation(principal)")
    public ResponseEntity<SupportEscalationResponse> pauseOrResumeSla(
            @PathVariable Long id,
            @Valid @RequestBody PauseSlaRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(escalationService.pauseOrResumeSla(id, request, principal));
    }

    @PostMapping("/{id}/resolution")
    @PreAuthorize("@supportSecurityEvaluator.canUpdateEscalation(principal)")
    public ResponseEntity<SupportEscalationResponse> resolveEscalation(
            @PathVariable Long id,
            @Valid @RequestBody ResolveEscalationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(escalationService.resolveEscalation(id, request, principal));
    }

    @PostMapping("/{id}/closure")
    @PreAuthorize("@supportSecurityEvaluator.canUpdateEscalation(principal)")
    public ResponseEntity<SupportEscalationResponse> closeEscalation(
            @PathVariable Long id,
            @Valid @RequestBody CloseEscalationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(escalationService.closeEscalation(id, request, principal));
    }

    @PostMapping("/{id}/reopen")
    @PreAuthorize("@supportSecurityEvaluator.canUpdateEscalation(principal)")
    public ResponseEntity<SupportEscalationResponse> reopenEscalation(
            @PathVariable Long id,
            @Valid @RequestBody ReopenEscalationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(escalationService.reopenEscalation(id, request, principal));
    }

    @PostMapping("/{id}/notes")
    @PreAuthorize("@supportSecurityEvaluator.canViewEscalations(principal)")
    public ResponseEntity<EscalationNoteResponse> addInternalNote(
            @PathVariable Long id,
            @Valid @RequestBody CreateInternalNoteRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(escalationService.addInternalNote(id, request, principal));
    }

    @GetMapping("/{id}/notes")
    @PreAuthorize("@supportSecurityEvaluator.canViewEscalations(principal)")
    public ResponseEntity<List<EscalationNoteResponse>> getInternalNotes(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(escalationService.getInternalNotes(id, principal));
    }

    @GetMapping("/{id}/ownership-history")
    @PreAuthorize("@supportSecurityEvaluator.canViewEscalations(principal)")
    public ResponseEntity<List<EscalationOwnershipHistoryResponse>> getOwnershipHistory(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(escalationService.getOwnershipHistory(id, principal));
    }

    @GetMapping("/{id}/timeline")
    @PreAuthorize("@supportSecurityEvaluator.canViewEscalations(principal)")
    public ResponseEntity<List<EscalationTimelineEventResponse>> getTimelineEvents(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(escalationService.getTimelineEvents(id, principal));
    }
}

