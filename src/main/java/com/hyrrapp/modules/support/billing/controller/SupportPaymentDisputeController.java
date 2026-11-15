package com.hyrrapp.modules.support.billing.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.*;
import com.hyrrapp.modules.support.billing.service.SupportPaymentDisputeService;
import com.hyrrapp.modules.support.billing.service.SupportRefundAuditService;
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
@RequestMapping("/api/v1/support/billing/disputes")
@RequiredArgsConstructor
public class SupportPaymentDisputeController {

    private final SupportPaymentDisputeService disputeService;
    private final SupportRefundAuditService auditService;

    @PostMapping
    @PreAuthorize("@supportSecurityEvaluator.canManageDisputes()")
    public ResponseEntity<PaymentDisputeResponse> createDispute(
            @Valid @RequestBody CreatePaymentDisputeRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(disputeService.createDispute(request, principal));
    }

    @GetMapping
    @PreAuthorize("@supportSecurityEvaluator.canViewRefunds()")
    public ResponseEntity<Page<PaymentDisputeResponse>> searchDisputes(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) Long transactionId,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return ResponseEntity.ok(disputeService.searchDisputes(
                status, category, priority, transactionId, query, pageable, principal));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canViewRefunds()")
    public ResponseEntity<PaymentDisputeResponse> getDisputeById(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(disputeService.getDisputeById(id, principal));
    }

    @GetMapping("/reference/{reference}")
    @PreAuthorize("@supportSecurityEvaluator.canViewRefunds()")
    public ResponseEntity<PaymentDisputeResponse> getDisputeByReference(
            @PathVariable String reference,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(disputeService.getDisputeByReference(reference, principal));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canManageDisputes()")
    public ResponseEntity<PaymentDisputeResponse> updateDispute(
            @PathVariable Long id,
            @RequestBody UpdatePaymentDisputeRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(disputeService.updateDispute(id, request, principal));
    }

    @PostMapping("/{id}/resolve")
    @PreAuthorize("@supportSecurityEvaluator.canManageDisputes()")
    public ResponseEntity<PaymentDisputeResponse> resolveDispute(
            @PathVariable Long id,
            @Valid @RequestBody ResolvePaymentDisputeRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(disputeService.resolveDispute(id, request, principal));
    }

    @PostMapping("/{id}/evidence")
    @PreAuthorize("@supportSecurityEvaluator.canManageDisputes()")
    public ResponseEntity<RefundDisputeEvidenceDto> addEvidence(
            @PathVariable Long id,
            @RequestBody RefundDisputeEvidenceDto evidenceDto,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(disputeService.addEvidence(id, evidenceDto, principal));
    }

    @GetMapping("/{id}/evidence")
    @PreAuthorize("@supportSecurityEvaluator.canViewRefunds()")
    public ResponseEntity<List<RefundDisputeEvidenceDto>> getDisputeEvidence(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(disputeService.getDisputeEvidence(id, principal));
    }

    @PostMapping("/{id}/notes")
    @PreAuthorize("@supportSecurityEvaluator.canManageDisputes()")
    public ResponseEntity<RefundDisputeNoteDto> addNote(
            @PathVariable Long id,
            @Valid @RequestBody CreateRefundDisputeNoteRequest noteRequest,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(disputeService.addNote(id, noteRequest, principal));
    }

    @GetMapping("/{id}/notes")
    @PreAuthorize("@supportSecurityEvaluator.canViewRefunds()")
    public ResponseEntity<List<RefundDisputeNoteDto>> getDisputeNotes(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(disputeService.getDisputeNotes(id, principal));
    }

    @GetMapping("/{id}/audit-events")
    @PreAuthorize("@supportSecurityEvaluator.canViewRefunds()")
    public ResponseEntity<List<RefundAuditEventDto>> getDisputeAuditEvents(
            @PathVariable Long id) {
        return ResponseEntity.ok(auditService.getDisputeAuditEvents(id));
    }
}
