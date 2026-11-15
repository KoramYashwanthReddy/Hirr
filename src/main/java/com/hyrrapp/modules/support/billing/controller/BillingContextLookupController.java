package com.hyrrapp.modules.support.billing.controller;

import com.hyrrapp.modules.support.billing.dto.InvoiceInvestigationDto;
import com.hyrrapp.modules.support.billing.dto.PaymentInvestigationDto;
import com.hyrrapp.modules.support.billing.service.BillingContextLookupService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/billing/context")
@RequiredArgsConstructor
public class BillingContextLookupController {

    private final BillingContextLookupService lookupService;

    @GetMapping("/subscriptions/{subscriptionId}/payments")
    @PreAuthorize("@supportSecurity.canViewBillingCases()")
    public ResponseEntity<List<PaymentInvestigationDto>> getPaymentsBySubscription(
            @PathVariable Long subscriptionId) {
        return ResponseEntity.ok(lookupService.getPaymentsBySubscription(subscriptionId));
    }

    @GetMapping("/payments/{transactionId}")
    @PreAuthorize("@supportSecurity.canViewBillingCases()")
    public ResponseEntity<PaymentInvestigationDto> getPaymentByTransactionId(
            @PathVariable Long transactionId) {
        return ResponseEntity.ok(lookupService.getPaymentByTransactionId(transactionId));
    }

    @GetMapping("/payments/by-number/{transactionNo}")
    @PreAuthorize("@supportSecurity.canViewBillingCases()")
    public ResponseEntity<PaymentInvestigationDto> getPaymentByTransactionNo(
            @PathVariable String transactionNo) {
        return ResponseEntity.ok(lookupService.getPaymentByTransactionNo(transactionNo));
    }

    @GetMapping("/subscriptions/{subscriptionId}/invoices")
    @PreAuthorize("@supportSecurity.canViewBillingCases()")
    public ResponseEntity<List<InvoiceInvestigationDto>> getInvoicesBySubscription(
            @PathVariable Long subscriptionId) {
        return ResponseEntity.ok(lookupService.getInvoicesBySubscription(subscriptionId));
    }

    @GetMapping("/invoices/{invoiceId}")
    @PreAuthorize("@supportSecurity.canViewBillingCases()")
    public ResponseEntity<InvoiceInvestigationDto> getInvoiceById(
            @PathVariable Long invoiceId) {
        return ResponseEntity.ok(lookupService.getInvoiceById(invoiceId));
    }

    @GetMapping("/invoices/by-number/{invoiceNumber}")
    @PreAuthorize("@supportSecurity.canViewBillingCases()")
    public ResponseEntity<InvoiceInvestigationDto> getInvoiceByNumber(
            @PathVariable String invoiceNumber) {
        return ResponseEntity.ok(lookupService.getInvoiceByNumber(invoiceNumber));
    }
}
