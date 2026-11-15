package com.hyrrapp.modules.support.billing.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.*;
import com.hyrrapp.modules.support.billing.service.BillingCommunicationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/billing")
@RequiredArgsConstructor
public class BillingCommunicationController {

    private final BillingCommunicationService communicationService;

    @PostMapping("/cases/{caseId}/notes")
    @PreAuthorize("@supportSecurity.canManageBillingCases()")
    public ResponseEntity<BillingNoteResponse> addInternalNote(
            @PathVariable Long caseId,
            @Valid @RequestBody CreateBillingNoteRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        BillingNoteResponse response = communicationService.addInternalNote(caseId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/cases/{caseId}/notes")
    @PreAuthorize("@supportSecurity.canViewBillingCases()")
    public ResponseEntity<List<BillingNoteResponse>> getInternalNotes(
            @PathVariable Long caseId) {
        return ResponseEntity.ok(communicationService.getInternalNotes(caseId));
    }

    @PostMapping("/cases/{caseId}/communications")
    @PreAuthorize("@supportSecurity.canManageBillingCases()")
    public ResponseEntity<BillingCommunicationResponse> sendCommunication(
            @PathVariable Long caseId,
            @Valid @RequestBody CreateBillingCommunicationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        BillingCommunicationResponse response = communicationService.sendCommunication(caseId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/cases/{caseId}/communications")
    @PreAuthorize("@supportSecurity.canViewBillingCases()")
    public ResponseEntity<List<BillingCommunicationResponse>> getCommunications(
            @PathVariable Long caseId,
            @RequestParam(defaultValue = "false") boolean customerVisibleOnly) {
        return ResponseEntity.ok(communicationService.getCommunications(caseId, customerVisibleOnly));
    }
}
