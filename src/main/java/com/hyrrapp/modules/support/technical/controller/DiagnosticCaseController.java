package com.hyrrapp.modules.support.technical.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.dto.*;
import com.hyrrapp.modules.support.technical.service.DiagnosticCaseService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/technical/cases")
@RequiredArgsConstructor
public class DiagnosticCaseController {

    private final DiagnosticCaseService diagnosticCaseService;

    @GetMapping
    @PreAuthorize("@supportSecurity.canViewTechnicalSupportWorkspace()")
    public ResponseEntity<Page<DiagnosticCaseDto>> searchCases(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String assignedEngineerId,
            @RequestParam(required = false) String owningTeamId,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by("updatedAt").descending());
        return ResponseEntity.ok(diagnosticCaseService.searchCases(
                status, severity, priority, category, assignedEngineerId, owningTeamId, search, pageable
        ));
    }

    @GetMapping("/{caseId}")
    @PreAuthorize("@supportSecurity.canViewTechnicalSupportWorkspace()")
    public ResponseEntity<DiagnosticCaseDto> getCaseById(@PathVariable String caseId) {
        return ResponseEntity.ok(diagnosticCaseService.getCaseById(caseId));
    }

    @GetMapping("/ref/{caseReference}")
    @PreAuthorize("@supportSecurity.canViewTechnicalSupportWorkspace()")
    public ResponseEntity<DiagnosticCaseDto> getCaseByReference(@PathVariable String caseReference) {
        return ResponseEntity.ok(diagnosticCaseService.getCaseByReference(caseReference));
    }

    @PostMapping
    @PreAuthorize("@supportSecurity.canManageDiagnosticCases()")
    public ResponseEntity<DiagnosticCaseDto> createCase(
            @Valid @RequestBody CreateDiagnosticCaseRequest request,
            Authentication authentication
    ) {
        String createdBy = resolveUserIdentifier(authentication);
        return new ResponseEntity<>(diagnosticCaseService.createCase(request, createdBy), HttpStatus.CREATED);
    }

    @PutMapping("/{caseId}")
    @PreAuthorize("@supportSecurity.canManageDiagnosticCases()")
    public ResponseEntity<DiagnosticCaseDto> updateCase(
            @PathVariable String caseId,
            @RequestBody UpdateDiagnosticCaseRequest request,
            Authentication authentication
    ) {
        String updatedBy = resolveUserIdentifier(authentication);
        return ResponseEntity.ok(diagnosticCaseService.updateCase(caseId, request, updatedBy));
    }

    @PostMapping("/{caseId}/assign")
    @PreAuthorize("@supportSecurity.canManageDiagnosticCases()")
    public ResponseEntity<DiagnosticCaseDto> assignCase(
            @PathVariable String caseId,
            @RequestBody AssignDiagnosticCaseRequest request,
            Authentication authentication
    ) {
        String actorId = resolveUserIdentifier(authentication);
        String actorName = resolveUserName(authentication);
        return ResponseEntity.ok(diagnosticCaseService.assignCase(caseId, request, actorId, actorName, "SUPPORT_ENGINEER"));
    }

    @PostMapping("/{caseId}/status")
    @PreAuthorize("@supportSecurity.canManageDiagnosticCases()")
    public ResponseEntity<DiagnosticCaseDto> transitionStatus(
            @PathVariable String caseId,
            @RequestBody Map<String, String> body,
            Authentication authentication
    ) {
        String targetStatus = body.get("status");
        String reason = body.get("reason");
        String actorId = resolveUserIdentifier(authentication);
        String actorName = resolveUserName(authentication);
        return ResponseEntity.ok(diagnosticCaseService.transitionStatus(caseId, targetStatus, reason, actorId, actorName, "SUPPORT_ENGINEER"));
    }

    @PostMapping("/{caseId}/notes")
    @PreAuthorize("@supportSecurity.canManageDiagnosticCases()")
    public ResponseEntity<InvestigationEntryDto> addInvestigationEntry(
            @PathVariable String caseId,
            @Valid @RequestBody CreateInvestigationEntryRequest request,
            Authentication authentication
    ) {
        String authorId = resolveUserIdentifier(authentication);
        String authorName = resolveUserName(authentication);
        return new ResponseEntity<>(diagnosticCaseService.addInvestigationEntry(caseId, request, authorId, authorName), HttpStatus.CREATED);
    }

    @GetMapping("/{caseId}/notes")
    @PreAuthorize("@supportSecurity.canViewTechnicalSupportWorkspace()")
    public ResponseEntity<List<InvestigationEntryDto>> getInvestigationEntries(
            @PathVariable String caseId,
            @RequestParam(defaultValue = "false") boolean customerFacingOnly
    ) {
        return ResponseEntity.ok(diagnosticCaseService.getInvestigationEntries(caseId, customerFacingOnly));
    }

    @PostMapping("/{caseId}/evidence")
    @PreAuthorize("@supportSecurity.canManageDiagnosticCases()")
    public ResponseEntity<EvidenceReferenceDto> addEvidence(
            @PathVariable String caseId,
            @Valid @RequestBody AddEvidenceReferenceRequest request,
            Authentication authentication
    ) {
        String authorId = resolveUserIdentifier(authentication);
        String authorName = resolveUserName(authentication);
        return new ResponseEntity<>(diagnosticCaseService.addEvidence(caseId, request, authorId, authorName), HttpStatus.CREATED);
    }

    @GetMapping("/{caseId}/evidence")
    @PreAuthorize("@supportSecurity.canViewTechnicalSupportWorkspace()")
    public ResponseEntity<List<EvidenceReferenceDto>> getEvidence(
            @PathVariable String caseId,
            @RequestParam(defaultValue = "false") boolean customerFacingOnly
    ) {
        return ResponseEntity.ok(diagnosticCaseService.getEvidence(caseId, customerFacingOnly));
    }

    @PostMapping("/{caseId}/relationships")
    @PreAuthorize("@supportSecurity.canManageDiagnosticCases()")
    public ResponseEntity<CaseRelationshipDto> addRelationship(
            @PathVariable String caseId,
            @Valid @RequestBody CreateCaseRelationshipRequest request,
            Authentication authentication
    ) {
        String createdBy = resolveUserIdentifier(authentication);
        return new ResponseEntity<>(diagnosticCaseService.addRelationship(caseId, request, createdBy), HttpStatus.CREATED);
    }

    @GetMapping("/{caseId}/relationships")
    @PreAuthorize("@supportSecurity.canViewTechnicalSupportWorkspace()")
    public ResponseEntity<List<CaseRelationshipDto>> getRelationships(@PathVariable String caseId) {
        return ResponseEntity.ok(diagnosticCaseService.getRelationships(caseId));
    }

    @DeleteMapping("/relationships/{relationshipId}")
    @PreAuthorize("@supportSecurity.canManageDiagnosticCases()")
    public ResponseEntity<Void> removeRelationship(
            @PathVariable String relationshipId,
            Authentication authentication
    ) {
        String actorId = resolveUserIdentifier(authentication);
        String actorName = resolveUserName(authentication);
        diagnosticCaseService.removeRelationship(relationshipId, actorId, actorName);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{caseId}/handoffs")
    @PreAuthorize("@supportSecurity.canManageDiagnosticCases()")
    public ResponseEntity<HandoffRecordDto> initiateHandoff(
            @PathVariable String caseId,
            @Valid @RequestBody InitiateHandoffRequest request,
            Authentication authentication
    ) {
        String actorId = resolveUserIdentifier(authentication);
        String actorName = resolveUserName(authentication);
        return new ResponseEntity<>(diagnosticCaseService.initiateHandoff(caseId, request, actorId, actorName), HttpStatus.CREATED);
    }

    @PostMapping("/handoffs/{handoffId}/complete")
    @PreAuthorize("@supportSecurity.canManageDiagnosticCases()")
    public ResponseEntity<HandoffRecordDto> completeHandoff(
            @PathVariable String handoffId,
            @Valid @RequestBody CompleteHandoffRequest request,
            Authentication authentication
    ) {
        String actorId = resolveUserIdentifier(authentication);
        String actorName = resolveUserName(authentication);
        return ResponseEntity.ok(diagnosticCaseService.completeHandoff(handoffId, request, actorId, actorName));
    }

    @GetMapping("/{caseId}/handoffs")
    @PreAuthorize("@supportSecurity.canViewTechnicalSupportWorkspace()")
    public ResponseEntity<List<HandoffRecordDto>> getHandoffs(@PathVariable String caseId) {
        return ResponseEntity.ok(diagnosticCaseService.getHandoffs(caseId));
    }

    @PostMapping("/{caseId}/resolve")
    @PreAuthorize("@supportSecurity.canResolveDiagnosticCase()")
    public ResponseEntity<DiagnosticCaseDto> resolveCase(
            @PathVariable String caseId,
            @Valid @RequestBody ResolveDiagnosticCaseRequest request,
            Authentication authentication
    ) {
        String resolvedBy = resolveUserIdentifier(authentication);
        return ResponseEntity.ok(diagnosticCaseService.resolveCase(caseId, request, resolvedBy));
    }

    @PostMapping("/{caseId}/reopen")
    @PreAuthorize("@supportSecurity.canReopenDiagnosticCase()")
    public ResponseEntity<DiagnosticCaseDto> reopenCase(
            @PathVariable String caseId,
            @Valid @RequestBody ReopenDiagnosticCaseRequest request,
            Authentication authentication
    ) {
        String reopenedBy = resolveUserIdentifier(authentication);
        return ResponseEntity.ok(diagnosticCaseService.reopenCase(caseId, request, reopenedBy));
    }

    @GetMapping("/{caseId}/activities")
    @PreAuthorize("@supportSecurity.canViewTechnicalSupportWorkspace()")
    public ResponseEntity<List<DiagnosticCaseActivityDto>> getActivities(@PathVariable String caseId) {
        return ResponseEntity.ok(diagnosticCaseService.getActivities(caseId));
    }

    private String resolveUserIdentifier(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal) {
            return principal.getEmail() != null ? principal.getEmail() : String.valueOf(principal.getId());
        }
        return "system";
    }

    private String resolveUserName(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal) {
            String firstName = principal.getFirstName();
            String lastName = principal.getLastName();
            if (firstName != null && !firstName.isBlank()) {
                return (lastName != null && !lastName.isBlank()) ? (firstName + " " + lastName) : firstName;
            }
            return principal.getEmail() != null ? principal.getEmail() : "User " + principal.getId();
        }
        return "System";
    }
}
