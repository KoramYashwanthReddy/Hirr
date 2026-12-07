package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.dto.invoice.InvoiceDeliveryResponseDto;
import com.hyrrapp.modules.billing.dto.invoice.InvoiceDocumentResponseDto;
import com.hyrrapp.modules.billing.dto.invoice.InvoiceResendRequestDto;
import com.hyrrapp.modules.billing.dto.invoice.InvoiceResponseDto;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entity.InvoiceDocumentEntity;
import com.hyrrapp.modules.billing.entity.InvoiceEntity;
import com.hyrrapp.modules.billing.invoice.service.InvoiceDocumentDeliveryService;
import com.hyrrapp.modules.billing.invoice.service.InvoiceDocumentManagementService;
import com.hyrrapp.modules.billing.invoice.service.InvoiceOrchestrationService;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.permission.BillingPermission;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping({"/api/v1/billing/customer/invoices", "/api/v1/billing/invoices", "/api/v1/invoices"})
@RequiredArgsConstructor
public class InvoiceCustomerController {

    private final InvoiceOrchestrationService invoiceService;
    private final InvoiceDocumentManagementService documentManagementService;
    private final InvoiceDocumentDeliveryService deliveryService;
    private final BillingOwnershipGuard billingOwnershipGuard;
    private final BillingAccountRepository billingAccountRepository;

    /**
     * Retrieves all invoices for the authenticated user or their active company account.
     */
    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<InvoiceResponseDto>>> getCustomerInvoices(
            @RequestParam(required = false) Long companyId,
            Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);

        Long effectiveCompanyId = companyId;
        Long effectiveUserId = (companyId == null) ? actor.getId() : null;

        // Verify company access if companyId is provided
        if (companyId != null) {
            billingOwnershipGuard.assertCompanyBillingPermission(auth, companyId, BillingPermission.BILLING_INVOICE_VIEW);
        }

        Long billingAccountId = null;
        if (effectiveCompanyId != null) {
            billingAccountId = billingAccountRepository.findByCompanyId(effectiveCompanyId)
                    .map(BillingAccountEntity::getId).orElse(null);
        } else if (effectiveUserId != null) {
            billingAccountId = billingAccountRepository.findByUserId(effectiveUserId)
                    .map(BillingAccountEntity::getId).orElse(null);
        }

        List<InvoiceResponseDto> invoices = invoiceService.getCustomerInvoices(
                billingAccountId, effectiveCompanyId, effectiveUserId);

        return ResponseEntity.ok(ApiResponse.success("Invoices retrieved successfully", invoices));
    }

    /**
     * Retrieves detailed invoice snapshot and line items for an authorized invoice.
     */
    @GetMapping("/{invoiceId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<InvoiceResponseDto>> getInvoiceDetails(
            @PathVariable Long invoiceId,
            Authentication auth) {
        // Enforce IDOR protection and tenant isolation
        billingOwnershipGuard.assertCanAccessInvoice(auth, invoiceId, BillingPermission.BILLING_INVOICE_VIEW);

        InvoiceResponseDto dto = invoiceService.getInvoiceDetail(invoiceId);
        return ResponseEntity.ok(ApiResponse.success("Invoice detail retrieved successfully", dto));
    }

    /**
     * Retrieves document metadata and generation status for an authorized customer invoice.
     */
    @GetMapping("/{invoiceId}/document")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<InvoiceDocumentResponseDto>> getDocumentMetadata(
            @PathVariable Long invoiceId,
            Authentication auth) {
        InvoiceEntity invoice = billingOwnershipGuard.assertCanAccessInvoice(auth, invoiceId, BillingPermission.BILLING_INVOICE_VIEW);
        InvoiceDocumentEntity doc = documentManagementService.ensureDocumentGenerated(invoice, auth.getName());
        return ResponseEntity.ok(ApiResponse.success("Document metadata retrieved", documentManagementService.toResponseDto(doc, invoice.getInvoiceNumber())));
    }

    /**
     * Retrieves the latest delivery status and attempt history for an authorized customer invoice.
     */
    @GetMapping("/{invoiceId}/delivery")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<InvoiceDeliveryResponseDto>> getDeliveryStatus(
            @PathVariable Long invoiceId,
            Authentication auth) {
        billingOwnershipGuard.assertCanAccessInvoice(auth, invoiceId, BillingPermission.BILLING_INVOICE_VIEW);
        InvoiceDeliveryResponseDto delivery = deliveryService.getLatestDelivery(invoiceId);
        return ResponseEntity.ok(ApiResponse.success("Delivery status retrieved", delivery));
    }

    /**
     * Requests an email resend for an authorized invoice with rate limiting protection.
     */
    @PostMapping("/{invoiceId}/resend")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<InvoiceDeliveryResponseDto>> resendInvoice(
            @PathVariable Long invoiceId,
            @Valid @RequestBody(required = false) InvoiceResendRequestDto request,
            Authentication auth) {
        billingOwnershipGuard.assertCanAccessInvoice(auth, invoiceId, BillingPermission.BILLING_INVOICE_DOWNLOAD);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        InvoiceDeliveryResponseDto response = deliveryService.resendInvoice(invoiceId, request, actor.getEmail(), false);
        return ResponseEntity.ok(ApiResponse.success("Invoice notification queued for delivery", response));
    }

    /**
     * Securely downloads or streams the official PDF invoice rendered from the immutable snapshot.
     */
    @GetMapping({"/{invoiceId}/download", "/{invoiceId}/document/download"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<byte[]> downloadInvoicePdf(
            @PathVariable Long invoiceId,
            Authentication auth) {
        InvoiceEntity invoice = billingOwnershipGuard.assertCanAccessInvoice(auth, invoiceId, BillingPermission.BILLING_INVOICE_DOWNLOAD);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);

        byte[] pdfBytes = documentManagementService.getDocumentBytesForDownload(
                invoiceId, actor.getEmail(), actor.getRole() != null ? actor.getRole().name() : "USER");

        String fileName = "Invoice-" + invoice.getInvoiceNumber() + ".pdf";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"")
                .header(HttpHeaders.CACHE_CONTROL, "private, no-cache, no-store, must-revalidate")
                .header(HttpHeaders.PRAGMA, "no-cache")
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.APPLICATION_PDF)
                .contentLength(pdfBytes.length)
                .body(pdfBytes);
    }
}
