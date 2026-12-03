package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.dto.invoice.*;
import com.hyrrapp.modules.billing.entity.InvoiceDocumentEntity;
import com.hyrrapp.modules.billing.entity.InvoiceEntity;
import com.hyrrapp.modules.billing.invoice.service.InvoiceDocumentDeliveryService;
import com.hyrrapp.modules.billing.invoice.service.InvoiceDocumentManagementService;
import com.hyrrapp.modules.billing.invoice.service.InvoiceOrchestrationService;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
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
@RequestMapping("/api/v1/billing/admin/invoices")
@RequiredArgsConstructor
public class InvoiceAdminController {

    private final InvoiceOrchestrationService invoiceService;
    private final InvoiceDocumentManagementService documentManagementService;
    private final InvoiceDocumentDeliveryService deliveryService;
    private final BillingOwnershipGuard billingOwnershipGuard;

    /**
     * Retrieves overall platform financial KPI metrics for invoices.
     */
    @GetMapping("/metrics")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<InvoiceMetricsDto>> getInvoiceMetrics(Authentication auth) {
        billingOwnershipGuard.assertPlatformAdmin(auth);
        InvoiceMetricsDto metrics = invoiceService.getInvoiceMetrics();
        return ResponseEntity.ok(ApiResponse.success("Invoice metrics retrieved successfully", metrics));
    }

    /**
     * Retrieves document generation and delivery operational KPI metrics.
     */
    @GetMapping("/documents/metrics")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<InvoiceDocumentMetricsDto>> getDocumentMetrics(Authentication auth) {
        billingOwnershipGuard.assertPlatformAdmin(auth);
        InvoiceDocumentMetricsDto metrics = documentManagementService.getDocumentMetrics();
        return ResponseEntity.ok(ApiResponse.success("Document metrics retrieved successfully", metrics));
    }

    /**
     * Lists and filters all invoices with status, payment status, and keyword search.
     */
    @GetMapping("/list")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<InvoiceResponseDto>>> getInvoices(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String paymentStatus,
            @RequestParam(required = false) String search,
            Authentication auth) {
        billingOwnershipGuard.assertPlatformAdmin(auth);
        List<InvoiceResponseDto> invoices = invoiceService.getFilteredInvoices(status, paymentStatus, search);
        return ResponseEntity.ok(ApiResponse.success("Filtered invoices retrieved successfully", invoices));
    }

    /**
     * Retrieves detailed invoice information including line items, snapshot, and payment history.
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<InvoiceResponseDto>> getInvoiceDetail(
            @PathVariable Long id,
            Authentication auth) {
        billingOwnershipGuard.assertPlatformAdmin(auth);
        InvoiceResponseDto invoice = invoiceService.getInvoiceDetail(id);
        return ResponseEntity.ok(ApiResponse.success("Invoice details retrieved successfully", invoice));
    }

    /**
     * Inspects latest document metadata for an invoice.
     */
    @GetMapping("/{id}/document")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<InvoiceDocumentResponseDto>> getInvoiceDocument(
            @PathVariable Long id,
            Authentication auth) {
        billingOwnershipGuard.assertPlatformAdmin(auth);
        InvoiceResponseDto invoice = invoiceService.getInvoiceDetail(id);
        InvoiceDocumentEntity doc = documentManagementService.getLatestDocument(id);
        return ResponseEntity.ok(ApiResponse.success("Document details retrieved", documentManagementService.toResponseDto(doc, invoice.getInvoiceNumber())));
    }

    /**
     * Inspects document version history for an invoice.
     */
    @GetMapping("/{id}/document/history")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<InvoiceDocumentResponseDto>>> getInvoiceDocumentHistory(
            @PathVariable Long id,
            Authentication auth) {
        billingOwnershipGuard.assertPlatformAdmin(auth);
        List<InvoiceDocumentResponseDto> history = documentManagementService.getDocumentHistory(id);
        return ResponseEntity.ok(ApiResponse.success("Document history retrieved", history));
    }

    /**
     * Explicitly voids an invoice with an auditable reason.
     */
    @PostMapping("/{id}/void")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<InvoiceResponseDto>> voidInvoice(
            @PathVariable Long id,
            @Valid @RequestBody InvoiceVoidRequestDto request,
            Authentication auth) {
        billingOwnershipGuard.assertPlatformAdmin(auth);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        InvoiceEntity voided = invoiceService.voidInvoice(id, request.getReason(), actor.getEmail());
        return ResponseEntity.ok(ApiResponse.success("Invoice voided successfully", invoiceService.toResponseDto(voided, true)));
    }

    /**
     * Issues an official credit note against an issued invoice with full audit tracking.
     */
    @PostMapping("/{id}/credit-note")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN', 'FINANCE_ADMIN')")
    public ResponseEntity<ApiResponse<InvoiceResponseDto>> issueCreditNote(
            @PathVariable Long id,
            @Valid @RequestBody InvoiceCreditNoteRequestDto request,
            Authentication auth) {
        billingOwnershipGuard.assertPlatformAdmin(auth);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        InvoiceEntity creditNote = invoiceService.issueCreditNote(id, request.getAmount(), request.getReason(), actor.getEmail());
        return ResponseEntity.ok(ApiResponse.success("Credit note issued successfully", invoiceService.toResponseDto(creditNote, true)));
    }

    /**
     * Regenerates the invoice PDF deterministically from the immutable persisted snapshot.
     */
    @PostMapping("/{id}/regenerate-pdf")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<InvoiceDocumentResponseDto>> regeneratePdf(
            @PathVariable Long id,
            @RequestBody(required = false) InvoiceRegenerateRequestDto request,
            Authentication auth) {
        billingOwnershipGuard.assertPlatformAdmin(auth);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        InvoiceResponseDto inv = invoiceService.getInvoiceDetail(id);
        InvoiceDocumentEntity regenerated = documentManagementService.regenerateDocument(id, request, actor.getEmail());
        return ResponseEntity.ok(ApiResponse.success("Invoice document regenerated from snapshot", documentManagementService.toResponseDto(regenerated, inv.getInvoiceNumber())));
    }

    /**
     * Retries storage for an invoice whose previous document storage attempt failed.
     */
    @PostMapping("/{id}/retry-storage")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<InvoiceDocumentResponseDto>> retryStorage(
            @PathVariable Long id,
            Authentication auth) {
        billingOwnershipGuard.assertPlatformAdmin(auth);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        InvoiceResponseDto inv = invoiceService.getInvoiceDetail(id);
        InvoiceDocumentEntity doc = documentManagementService.retryDocumentStorage(id, actor.getEmail());
        return ResponseEntity.ok(ApiResponse.success("Document storage retried successfully", documentManagementService.toResponseDto(doc, inv.getInvoiceNumber())));
    }

    /**
     * Performs cryptographic integrity check comparing storage checksum against database records.
     */
    @GetMapping("/{id}/verify-integrity")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<InvoiceIntegrityCheckResponseDto>> verifyIntegrity(
            @PathVariable Long id,
            Authentication auth) {
        billingOwnershipGuard.assertPlatformAdmin(auth);
        InvoiceIntegrityCheckResponseDto result = documentManagementService.verifyDocumentIntegrity(id);
        return ResponseEntity.ok(ApiResponse.success("Document integrity check completed", result));
    }

    /**
     * Administratively triggers or resends an invoice notification.
     */
    @PostMapping("/{id}/resend")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<InvoiceDeliveryResponseDto>> resendNotification(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) InvoiceResendRequestDto request,
            Authentication auth) {
        billingOwnershipGuard.assertPlatformAdmin(auth);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        InvoiceDeliveryResponseDto response = deliveryService.resendInvoice(id, request, actor.getEmail(), true);
        return ResponseEntity.ok(ApiResponse.success("Invoice notification resent successfully", response));
    }

    /**
     * Retrieves delivery attempt history for an invoice.
     */
    @GetMapping("/{id}/delivery")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<InvoiceDeliveryResponseDto>>> getDeliveryHistory(
            @PathVariable Long id,
            Authentication auth) {
        billingOwnershipGuard.assertPlatformAdmin(auth);
        List<InvoiceDeliveryResponseDto> history = deliveryService.getDeliveryHistory(id);
        return ResponseEntity.ok(ApiResponse.success("Delivery history retrieved", history));
    }

    /**
     * Downloads invoice PDF document.
     */
    @GetMapping("/{id}/download")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> downloadInvoicePdf(
            @PathVariable Long id,
            Authentication auth) {
        billingOwnershipGuard.assertPlatformAdmin(auth);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        InvoiceResponseDto invoice = invoiceService.getInvoiceDetail(id);
        byte[] pdfBytes = documentManagementService.getDocumentBytesForDownload(
                id, actor.getEmail(), actor.getRole() != null ? actor.getRole().name() : "ADMIN");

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

    /**
     * Generates a new invoice from authoritative server-side billing data.
     */
    @PostMapping("/generate")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<InvoiceResponseDto>> generateInvoice(
            @RequestBody InvoiceGenerationRequestDto request,
            Authentication auth) {
        billingOwnershipGuard.assertPlatformAdmin(auth);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        InvoiceEntity invoice = invoiceService.generateOrGetInvoice(request, actor.getEmail());
        return ResponseEntity.ok(ApiResponse.success("Invoice generated successfully", invoiceService.toResponseDto(invoice, true)));
    }
}
