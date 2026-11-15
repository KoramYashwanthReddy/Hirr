package com.hyrrapp.modules.support.billing.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.*;
import com.hyrrapp.modules.support.billing.service.PaymentFailureDiagnosisService;
import com.hyrrapp.modules.support.billing.service.PaymentTransactionInvestigationService;
import com.hyrrapp.modules.support.billing.service.TransactionRelationshipService;
import com.hyrrapp.modules.support.billing.service.TransactionStatusVerificationService;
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
@RequestMapping("/api/v1/support/billing")
@RequiredArgsConstructor
public class PaymentTransactionInvestigationController {

    private final PaymentTransactionInvestigationService investigationService;
    private final PaymentFailureDiagnosisService diagnosisService;
    private final TransactionStatusVerificationService verificationService;
    private final TransactionRelationshipService relationshipService;

    // --- Transactions Queue & Statistics ---

    @GetMapping("/transactions/stats")
    @PreAuthorize("@supportSecurityEvaluator.canViewTransactions()")
    public ResponseEntity<TransactionInvestigationStatsResponse> getStats(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(investigationService.getStats(principal));
    }

    @GetMapping("/transactions")
    @PreAuthorize("@supportSecurityEvaluator.canViewTransactions()")
    public ResponseEntity<Page<TransactionDetailResponse>> searchTransactions(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) Long subscriptionId,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return ResponseEntity.ok(investigationService.searchTransactions(
                status, customerId, subscriptionId, query, pageable, principal));
    }

    @GetMapping("/transactions/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canViewTransactions()")
    public ResponseEntity<TransactionDetailResponse> getTransactionDetail(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(investigationService.getTransactionDetail(id, principal));
    }

    @GetMapping("/transactions/no/{transactionNo}")
    @PreAuthorize("@supportSecurityEvaluator.canViewTransactions()")
    public ResponseEntity<TransactionDetailResponse> getTransactionByNo(
            @PathVariable String transactionNo,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(investigationService.getTransactionByNo(transactionNo, principal));
    }

    @GetMapping("/transactions/{id}/duplicates")
    @PreAuthorize("@supportSecurityEvaluator.canViewTransactions()")
    public ResponseEntity<List<DuplicateTransactionCandidateDto>> findDuplicateCandidates(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(investigationService.findDuplicateCandidates(id, principal));
    }

    @GetMapping("/transactions/{id}/diagnosis")
    @PreAuthorize("@supportSecurityEvaluator.canViewTransactions()")
    public ResponseEntity<PaymentFailureDiagnosisDto> diagnoseFailure(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(diagnosisService.diagnoseFailure(id, principal));
    }

    @PostMapping("/transactions/{id}/verify")
    @PreAuthorize("@supportSecurityEvaluator.canVerifyTransactions()")
    public ResponseEntity<TransactionStatusVerificationDto> verifyTransactionStatus(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(verificationService.verifyTransactionStatus(id, principal));
    }

    @GetMapping("/transactions/{id}/relationships")
    @PreAuthorize("@supportSecurityEvaluator.canViewTransactions()")
    public ResponseEntity<TransactionRelationshipsDto> getRelationships(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(relationshipService.getRelationships(id, principal));
    }

    // --- Transaction Investigations Lifecycle ---

    @PostMapping("/transaction-investigations")
    @PreAuthorize("@supportSecurityEvaluator.canInvestigateTransactions()")
    public ResponseEntity<TransactionInvestigationResponse> createInvestigation(
            @Valid @RequestBody CreateTransactionInvestigationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return new ResponseEntity<>(investigationService.createInvestigation(request, principal), HttpStatus.CREATED);
    }

    @GetMapping("/transaction-investigations/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canViewTransactions()")
    public ResponseEntity<TransactionInvestigationResponse> getInvestigationById(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(investigationService.getInvestigationById(id, principal));
    }

    @GetMapping("/transaction-investigations/tx/{transactionId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewTransactions()")
    public ResponseEntity<List<TransactionInvestigationResponse>> getInvestigationsByTransactionId(
            @PathVariable Long transactionId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(investigationService.getInvestigationsByTransactionId(transactionId, principal));
    }

    @GetMapping("/transaction-investigations")
    @PreAuthorize("@supportSecurityEvaluator.canViewTransactions()")
    public ResponseEntity<Page<TransactionInvestigationResponse>> searchInvestigations(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String discrepancyType,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return ResponseEntity.ok(investigationService.searchInvestigations(
                status, category, discrepancyType, query, pageable, principal));
    }

    @PutMapping("/transaction-investigations/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canInvestigateTransactions()")
    public ResponseEntity<TransactionInvestigationResponse> updateInvestigation(
            @PathVariable Long id,
            @Valid @RequestBody UpdateTransactionInvestigationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(investigationService.updateInvestigation(id, request, principal));
    }

    @PostMapping("/transaction-investigations/{id}/resolve")
    @PreAuthorize("@supportSecurityEvaluator.canResolveTransactionInvestigation()")
    public ResponseEntity<TransactionInvestigationResponse> resolveInvestigation(
            @PathVariable Long id,
            @Valid @RequestBody ResolveTransactionInvestigationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(investigationService.resolveInvestigation(id, request, principal));
    }

    @PostMapping("/transaction-investigations/{id}/notes")
    @PreAuthorize("@supportSecurityEvaluator.canInvestigateTransactions()")
    public ResponseEntity<InvestigationNoteResponse> addInvestigationNote(
            @PathVariable Long id,
            @Valid @RequestBody CreateInvestigationNoteRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return new ResponseEntity<>(investigationService.addInvestigationNote(id, request, principal), HttpStatus.CREATED);
    }

    @GetMapping("/transaction-investigations/{id}/notes")
    @PreAuthorize("@supportSecurityEvaluator.canViewTransactions()")
    public ResponseEntity<List<InvestigationNoteResponse>> getInvestigationNotes(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(investigationService.getInvestigationNotes(id, principal));
    }

    @GetMapping("/transaction-investigations/{id}/events")
    @PreAuthorize("@supportSecurityEvaluator.canViewTransactions()")
    public ResponseEntity<List<TransactionInvestigationEventResponse>> getInvestigationEvents(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(investigationService.getInvestigationEvents(id, principal));
    }
}

