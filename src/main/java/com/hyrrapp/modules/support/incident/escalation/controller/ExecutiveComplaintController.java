package com.hyrrapp.modules.support.incident.escalation.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.incident.escalation.dto.*;
import com.hyrrapp.modules.support.incident.escalation.service.ExecutiveComplaintService;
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
@RequestMapping("/api/v1/support/executive-complaints")
@RequiredArgsConstructor
public class ExecutiveComplaintController {

    private final ExecutiveComplaintService complaintService;

    @PostMapping
    @PreAuthorize("@supportSecurityEvaluator.canCreateExecutiveComplaint(principal)")
    public ResponseEntity<ExecutiveComplaintResponse> createComplaint(
            @Valid @RequestBody CreateExecutiveComplaintRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        ExecutiveComplaintResponse response = complaintService.createComplaint(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canViewExecutiveComplaints(principal)")
    public ResponseEntity<ExecutiveComplaintResponse> getComplaintById(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(complaintService.getComplaintById(id, principal));
    }

    @GetMapping("/reference/{reference}")
    @PreAuthorize("@supportSecurityEvaluator.canViewExecutiveComplaints(principal)")
    public ResponseEntity<ExecutiveComplaintResponse> getComplaintByReference(
            @PathVariable String reference,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(complaintService.getComplaintByReference(reference, principal));
    }

    @GetMapping
    @PreAuthorize("@supportSecurityEvaluator.canViewExecutiveComplaints(principal)")
    public ResponseEntity<Page<ExecutiveComplaintResponse>> searchComplaints(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String confidentiality,
            @RequestParam(required = false) String query,
            @PageableDefault(size = 20) Pageable pageable,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(complaintService.searchComplaints(status, category, confidentiality, query, pageable, principal));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canManageExecutiveComplaint(principal)")
    public ResponseEntity<ExecutiveComplaintResponse> updateComplaint(
            @PathVariable Long id,
            @Valid @RequestBody UpdateExecutiveComplaintRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(complaintService.updateComplaint(id, request, principal));
    }

    @PostMapping("/{id}/outcome")
    @PreAuthorize("@supportSecurityEvaluator.canManageExecutiveComplaint(principal)")
    public ResponseEntity<ExecutiveComplaintResponse> recordOutcome(
            @PathVariable Long id,
            @Valid @RequestBody RecordComplaintOutcomeRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(complaintService.recordOutcome(id, request, principal));
    }

    @PostMapping("/{id}/notes")
    @PreAuthorize("@supportSecurityEvaluator.canViewExecutiveComplaints(principal)")
    public ResponseEntity<EscalationNoteResponse> addComplaintNote(
            @PathVariable Long id,
            @Valid @RequestBody CreateInternalNoteRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(complaintService.addComplaintNote(id, request, principal));
    }

    @GetMapping("/{id}/notes")
    @PreAuthorize("@supportSecurityEvaluator.canViewExecutiveComplaints(principal)")
    public ResponseEntity<List<EscalationNoteResponse>> getComplaintNotes(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(complaintService.getComplaintNotes(id, principal));
    }
}

