package com.hyrrapp.modules.support.trustsafety.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.trustsafety.dto.*;
import com.hyrrapp.modules.support.trustsafety.service.TrustSafetyInvestigationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/trust-safety/investigations")
@RequiredArgsConstructor
public class TrustSafetyInvestigationController {

    private final TrustSafetyInvestigationService investigationService;

    @PostMapping
    @PreAuthorize("@supportSecurityEvaluator.canCreateTrustSafetyInvestigation()")
    public ResponseEntity<TrustSafetyInvestigationResponse> registerInvestigation(
            @Valid @RequestBody RegisterInvestigationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(investigationService.registerInvestigation(request, principal));
    }

    @GetMapping
    @PreAuthorize("@supportSecurityEvaluator.canViewTrustSafetyDashboard()")
    public ResponseEntity<Page<TrustSafetyInvestigationResponse>> searchInvestigations(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String assignedInvestigatorId,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String direction,
            @AuthenticationPrincipal UserPrincipal principal) {
        Sort sort = Sort.by(Sort.Direction.fromString(direction), sortBy);
        Pageable pageable = PageRequest.of(page, size, sort);
        return ResponseEntity.ok(investigationService.searchInvestigations(status, severity, category, assignedInvestigatorId, query, pageable, principal));
    }

    @GetMapping("/{id}")
    public ResponseEntity<TrustSafetyInvestigationResponse> getInvestigationById(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(investigationService.getInvestigationById(id, principal));
    }

    @GetMapping("/ref/{reference}")
    public ResponseEntity<TrustSafetyInvestigationResponse> getInvestigationByReference(
            @PathVariable String reference,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(investigationService.getInvestigationByReference(reference, principal));
    }

    @PostMapping("/{id}/assign")
    @PreAuthorize("@supportSecurityEvaluator.canAssignTrustSafetyInvestigation()")
    public ResponseEntity<TrustSafetyInvestigationResponse> assignInvestigator(
            @PathVariable Long id,
            @Valid @RequestBody AssignInvestigatorRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(investigationService.assignInvestigator(id, request, principal));
    }

    @PostMapping("/{id}/transition")
    @PreAuthorize("@supportSecurityEvaluator.canTransitionTrustSafetyStatus()")
    public ResponseEntity<TrustSafetyInvestigationResponse> transitionStatus(
            @PathVariable Long id,
            @Valid @RequestBody TransitionInvestigationStatusRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(investigationService.transitionStatus(id, request, principal));
    }

    @PostMapping("/{id}/escalate")
    @PreAuthorize("@supportSecurityEvaluator.canEscalateTrustSafetyInvestigation()")
    public ResponseEntity<TrustSafetyInvestigationResponse> escalateInvestigation(
            @PathVariable Long id,
            @Valid @RequestBody EscalateInvestigationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(investigationService.escalateInvestigation(id, request, principal));
    }

    @PostMapping("/{id}/close")
    @PreAuthorize("@supportSecurityEvaluator.canCloseTrustSafetyInvestigation()")
    public ResponseEntity<TrustSafetyInvestigationResponse> closeInvestigation(
            @PathVariable Long id,
            @Valid @RequestBody CloseInvestigationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(investigationService.closeInvestigation(id, request, principal));
    }

    @PostMapping("/{id}/reopen")
    @PreAuthorize("@supportSecurityEvaluator.canReopenTrustSafetyInvestigation()")
    public ResponseEntity<TrustSafetyInvestigationResponse> reopenInvestigation(
            @PathVariable Long id,
            @Valid @RequestBody ReopenInvestigationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(investigationService.reopenInvestigation(id, request, principal));
    }

    @PostMapping("/{id}/conflict-override")
    @PreAuthorize("@supportSecurityEvaluator.canOverrideTrustSafetyConflict()")
    public ResponseEntity<TrustSafetyInvestigationResponse> overrideConflict(
            @PathVariable Long id,
            @Valid @RequestBody OverrideConflictRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(investigationService.overrideConflict(id, request, principal));
    }

    @PostMapping("/{id}/notes")
    @PreAuthorize("@supportSecurityEvaluator.canAddTrustSafetyNote()")
    public ResponseEntity<InvestigationNoteResponse> addNote(
            @PathVariable Long id,
            @Valid @RequestBody CreateInvestigationNoteRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(investigationService.addNote(id, request, principal));
    }

    @GetMapping("/{id}/notes")
    public ResponseEntity<List<InvestigationNoteResponse>> getNotes(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(investigationService.getNotes(id, principal));
    }

    @PostMapping("/{id}/related-entities")
    @PreAuthorize("@supportSecurityEvaluator.canCreateTrustSafetyInvestigation()")
    public ResponseEntity<RelatedEntityResponse> addRelatedEntity(
            @PathVariable Long id,
            @Valid @RequestBody AddRelatedEntityRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(investigationService.addRelatedEntity(id, request, principal));
    }

    @DeleteMapping("/{id}/related-entities/{entityId}")
    @PreAuthorize("@supportSecurityEvaluator.canCreateTrustSafetyInvestigation()")
    public ResponseEntity<Void> removeRelatedEntity(
            @PathVariable Long id,
            @PathVariable Long entityId,
            @AuthenticationPrincipal UserPrincipal principal) {
        investigationService.removeRelatedEntity(id, entityId, principal);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/related-entities")
    public ResponseEntity<List<RelatedEntityResponse>> getRelatedEntities(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(investigationService.getRelatedEntities(id, principal));
    }

    @PostMapping("/{id}/evidence")
    @PreAuthorize("@supportSecurityEvaluator.canCreateTrustSafetyInvestigation()")
    public ResponseEntity<EvidenceReferenceResponse> addEvidenceReference(
            @PathVariable Long id,
            @Valid @RequestBody AddEvidenceReferenceRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(investigationService.addEvidenceReference(id, request, principal));
    }

    @GetMapping("/{id}/evidence")
    public ResponseEntity<List<EvidenceReferenceResponse>> getEvidenceReferences(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(investigationService.getEvidenceReferences(id, principal));
    }

    @GetMapping("/{id}/assignments")
    public ResponseEntity<List<InvestigationAssignmentResponse>> getAssignmentHistory(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(investigationService.getAssignmentHistory(id, principal));
    }

    @GetMapping("/{id}/audits")
    public ResponseEntity<List<InvestigationAuditDto>> getAuditEvents(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(investigationService.getAuditEvents(id, principal));
    }
}

