package com.hyrrapp.modules.support.billing.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.InvoiceVerificationDto;
import com.hyrrapp.modules.support.billing.dto.IssuePaymentReceiptRequest;
import com.hyrrapp.modules.support.billing.dto.ReceiptVerificationDto;
import com.hyrrapp.modules.support.billing.service.InvoiceReceiptVerificationService;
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

@RestController
@RequestMapping("/api/v1/support/billing")
@RequiredArgsConstructor
public class InvoiceReceiptInvestigationController {

    private final InvoiceReceiptVerificationService invoiceReceiptService;

    @GetMapping("/invoices/{id}/verify")
    @PreAuthorize("@supportSecurityEvaluator.canViewTransactions()")
    public ResponseEntity<InvoiceVerificationDto> verifyInvoice(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(invoiceReceiptService.verifyInvoice(id, principal));
    }

    @GetMapping("/invoices/tx/{transactionId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewTransactions()")
    public ResponseEntity<InvoiceVerificationDto> getInvoiceByTransactionId(
            @PathVariable Long transactionId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(invoiceReceiptService.getInvoiceByTransactionId(transactionId, principal));
    }

    @GetMapping("/receipts/{id}/verify")
    @PreAuthorize("@supportSecurityEvaluator.canViewTransactions()")
    public ResponseEntity<ReceiptVerificationDto> verifyReceipt(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(invoiceReceiptService.verifyReceipt(id, principal));
    }

    @GetMapping("/receipts/tx/{transactionId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewTransactions()")
    public ResponseEntity<ReceiptVerificationDto> getReceiptByTransactionId(
            @PathVariable Long transactionId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(invoiceReceiptService.getReceiptByTransactionId(transactionId, principal));
    }

    @PostMapping("/receipts")
    @PreAuthorize("@supportSecurityEvaluator.canManageReceipts()")
    public ResponseEntity<ReceiptVerificationDto> issueOrRegenerateReceipt(
            @Valid @RequestBody IssuePaymentReceiptRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return new ResponseEntity<>(invoiceReceiptService.issueOrRegenerateReceipt(request, principal), HttpStatus.CREATED);
    }

    @GetMapping("/receipts")
    @PreAuthorize("@supportSecurityEvaluator.canViewTransactions()")
    public ResponseEntity<Page<ReceiptVerificationDto>> searchReceipts(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "issuedAt"));
        return ResponseEntity.ok(invoiceReceiptService.searchReceipts(status, query, pageable, principal));
    }
}

