package com.hyrrapp.modules.support.technical.troubleshooting.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.troubleshooting.dto.*;
import com.hyrrapp.modules.support.technical.troubleshooting.service.DiagnosticTroubleshootingService;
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
@RequestMapping("/api/v1/support/technical/troubleshooting")
@RequiredArgsConstructor
public class DiagnosticTroubleshootingController {

    private final DiagnosticTroubleshootingService troubleshootingService;

    // =========================================================================
    // Error Observations
    // =========================================================================

    @PostMapping("/errors")
    @PreAuthorize("@supportSecurity.canManageDiagnosticTroubleshooting()")
    public ResponseEntity<DiagnosticErrorObservationDto> recordError(
            @Valid @RequestBody CreateErrorObservationRequest request,
            Authentication authentication
    ) {
        String createdBy = resolveUserIdentifier(authentication);
        return new ResponseEntity<>(troubleshootingService.recordErrorObservation(request, createdBy), HttpStatus.CREATED);
    }

    @GetMapping("/errors")
    @PreAuthorize("@supportSecurity.canViewDiagnosticTroubleshooting()")
    public ResponseEntity<Page<DiagnosticErrorObservationDto>> searchErrors(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String serviceComponent,
            @RequestParam(required = false) String caseId,
            @RequestParam(required = false) Integer httpStatus,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by("createdAt").descending());
        return ResponseEntity.ok(troubleshootingService.searchErrors(
                category, status, serviceComponent, caseId, httpStatus, query, pageable
        ));
    }

    @GetMapping("/errors/{errorId}")
    @PreAuthorize("@supportSecurity.canViewDiagnosticTroubleshooting()")
    public ResponseEntity<DiagnosticErrorObservationDto> getError(@PathVariable String errorId) {
        return ResponseEntity.ok(troubleshootingService.getErrorObservation(errorId));
    }

    @PostMapping("/errors/{errorId}/associate")
    @PreAuthorize("@supportSecurity.canManageDiagnosticTroubleshooting()")
    public ResponseEntity<DiagnosticErrorObservationDto> associateErrorWithCase(
            @PathVariable String errorId,
            @Valid @RequestBody AssociateErrorWithCaseRequest request,
            Authentication authentication
    ) {
        String actorId = resolveUserIdentifier(authentication);
        String actorName = resolveUserName(authentication);
        String actorRole = resolveUserRole(authentication);
        return ResponseEntity.ok(troubleshootingService.associateErrorWithCase(
                errorId, request.getCaseId(), actorId, actorName, actorRole
        ));
    }

    @GetMapping("/cases/{caseId}/errors")
    @PreAuthorize("@supportSecurity.canViewDiagnosticTroubleshooting()")
    public ResponseEntity<List<DiagnosticErrorObservationDto>> listErrorsForCase(@PathVariable String caseId) {
        return ResponseEntity.ok(troubleshootingService.listErrorsForCase(caseId));
    }

    // =========================================================================
    // Playbooks
    // =========================================================================

    @GetMapping("/playbooks")
    @PreAuthorize("@supportSecurity.canViewDiagnosticTroubleshooting()")
    public ResponseEntity<List<TroubleshootingPlaybookDto>> listPlaybooks(
            @RequestParam(required = false) String category
    ) {
        return ResponseEntity.ok(troubleshootingService.listActivePlaybooks(category));
    }

    @GetMapping("/playbooks/{playbookId}")
    @PreAuthorize("@supportSecurity.canViewDiagnosticTroubleshooting()")
    public ResponseEntity<TroubleshootingPlaybookDto> getPlaybook(@PathVariable String playbookId) {
        return ResponseEntity.ok(troubleshootingService.getPlaybook(playbookId));
    }

    // =========================================================================
    // Troubleshooting Attempts
    // =========================================================================

    @PostMapping("/attempts")
    @PreAuthorize("@supportSecurity.canManageDiagnosticTroubleshooting()")
    public ResponseEntity<TroubleshootingAttemptDto> startAttempt(
            @Valid @RequestBody StartTroubleshootingAttemptRequest request,
            Authentication authentication
    ) {
        String engineerId = resolveUserIdentifier(authentication);
        String engineerName = resolveUserName(authentication);
        return new ResponseEntity<>(troubleshootingService.startTroubleshootingAttempt(request, engineerId, engineerName), HttpStatus.CREATED);
    }

    @PostMapping("/attempts/{attemptId}/steps")
    @PreAuthorize("@supportSecurity.canManageDiagnosticTroubleshooting()")
    public ResponseEntity<TroubleshootingStepResultDto> recordStepResult(
            @PathVariable String attemptId,
            @Valid @RequestBody RecordStepResultRequest request,
            Authentication authentication
    ) {
        String engineerId = resolveUserIdentifier(authentication);
        return ResponseEntity.ok(troubleshootingService.recordStepResult(attemptId, request, engineerId));
    }

    @PostMapping("/attempts/{attemptId}/complete")
    @PreAuthorize("@supportSecurity.canRecordTroubleshootingOutcome()")
    public ResponseEntity<TroubleshootingAttemptDto> completeAttempt(
            @PathVariable String attemptId,
            @Valid @RequestBody CompleteTroubleshootingAttemptRequest request,
            Authentication authentication
    ) {
        String engineerId = resolveUserIdentifier(authentication);
        String engineerName = resolveUserName(authentication);
        String actorRole = resolveUserRole(authentication);
        return ResponseEntity.ok(troubleshootingService.completeTroubleshootingAttempt(
                attemptId, request, engineerId, engineerName, actorRole
        ));
    }

    @PostMapping("/attempts/{attemptId}/cancel")
    @PreAuthorize("@supportSecurity.canManageDiagnosticTroubleshooting()")
    public ResponseEntity<TroubleshootingAttemptDto> cancelAttempt(
            @PathVariable String attemptId,
            @RequestBody(required = false) Map<String, String> payload,
            Authentication authentication
    ) {
        String engineerId = resolveUserIdentifier(authentication);
        String engineerName = resolveUserName(authentication);
        String actorRole = resolveUserRole(authentication);
        String reason = payload != null ? payload.getOrDefault("reason", "Cancelled by engineer") : "Cancelled by engineer";
        return ResponseEntity.ok(troubleshootingService.cancelTroubleshootingAttempt(
                attemptId, reason, engineerId, engineerName, actorRole
        ));
    }

    @GetMapping("/attempts/{attemptId}")
    @PreAuthorize("@supportSecurity.canViewDiagnosticTroubleshooting()")
    public ResponseEntity<TroubleshootingAttemptDto> getAttempt(@PathVariable String attemptId) {
        return ResponseEntity.ok(troubleshootingService.getTroubleshootingAttempt(attemptId));
    }

    @GetMapping("/cases/{caseId}/attempts")
    @PreAuthorize("@supportSecurity.canViewDiagnosticTroubleshooting()")
    public ResponseEntity<List<TroubleshootingAttemptDto>> listAttemptsForCase(@PathVariable String caseId) {
        return ResponseEntity.ok(troubleshootingService.listAttemptsForCase(caseId));
    }

    // =========================================================================
    // Summary
    // =========================================================================

    @GetMapping("/summary")
    @PreAuthorize("@supportSecurity.canViewDiagnosticTroubleshooting()")
    public ResponseEntity<TroubleshootingSummaryDto> getSummary() {
        return ResponseEntity.ok(troubleshootingService.getTroubleshootingSummary());
    }

    // =========================================================================
    // Private Helpers
    // =========================================================================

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

    private String resolveUserRole(Authentication authentication) {
        if (authentication != null && authentication.getAuthorities() != null && !authentication.getAuthorities().isEmpty()) {
            return authentication.getAuthorities().iterator().next().getAuthority();
        }
        return "ROLE_TECHNICAL_SUPPORT_ENGINEER";
    }
}

