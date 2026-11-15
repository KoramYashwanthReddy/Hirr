package com.hyrrapp.modules.support.incident.escalation.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.incident.escalation.dto.EscalationDecisionResponse;
import com.hyrrapp.modules.support.incident.escalation.dto.RecordManagerialDecisionRequest;
import com.hyrrapp.modules.support.incident.escalation.service.EscalationDecisionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/escalation-decisions")
@RequiredArgsConstructor
public class EscalationDecisionController {

    private final EscalationDecisionService decisionService;

    @PostMapping
    @PreAuthorize("@supportSecurityEvaluator.canRecordEscalationDecision(principal)")
    public ResponseEntity<EscalationDecisionResponse> recordDecision(
            @Valid @RequestBody RecordManagerialDecisionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        EscalationDecisionResponse response = decisionService.recordDecision(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canViewEscalations(principal)")
    public ResponseEntity<EscalationDecisionResponse> getDecisionById(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(decisionService.getDecisionById(id, principal));
    }

    @GetMapping("/reference/{reference}")
    @PreAuthorize("@supportSecurityEvaluator.canViewEscalations(principal)")
    public ResponseEntity<EscalationDecisionResponse> getDecisionByReference(
            @PathVariable String reference,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(decisionService.getDecisionByReference(reference, principal));
    }

    @GetMapping("/escalation/{escalationId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewEscalations(principal)")
    public ResponseEntity<List<EscalationDecisionResponse>> getDecisionsByEscalation(
            @PathVariable Long escalationId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(decisionService.getDecisionsByEscalationId(escalationId, principal));
    }

    @GetMapping("/complaint/{complaintId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewExecutiveComplaints(principal)")
    public ResponseEntity<List<EscalationDecisionResponse>> getDecisionsByComplaint(
            @PathVariable Long complaintId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(decisionService.getDecisionsByComplaintId(complaintId, principal));
    }
}

