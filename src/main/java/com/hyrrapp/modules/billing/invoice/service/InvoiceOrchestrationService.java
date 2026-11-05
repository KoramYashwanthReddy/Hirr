package com.hyrrapp.modules.billing.invoice.service;

import com.hyrrapp.modules.billing.dto.invoice.InvoiceGenerationRequestDto;
import com.hyrrapp.modules.billing.dto.invoice.InvoiceMetricsDto;
import com.hyrrapp.modules.billing.dto.invoice.InvoiceResponseDto;
import com.hyrrapp.modules.billing.entity.InvoiceEntity;

import java.math.BigDecimal;
import java.util.List;

public interface InvoiceOrchestrationService {

    /**
     * Idempotently generates or retrieves an existing invoice for a billing event.
     */
    InvoiceEntity generateOrGetInvoice(InvoiceGenerationRequestDto request, String actorEmail);

    /**
     * Marks an invoice paid upon authoritative payment verification without altering line prices.
     */
    InvoiceEntity markInvoicePaid(Long invoiceId, Long transactionId, BigDecimal amountPaid, String actorEmail);

    /**
     * Records a refund against an invoice without erasing or modifying the original invoice totals.
     */
    InvoiceEntity recordInvoiceRefund(Long invoiceId, BigDecimal refundAmount, String refundReason, String actorEmail);

    /**
     * Explicitly and safely voids an eligible invoice with an audit trail.
     */
    InvoiceEntity voidInvoice(Long invoiceId, String reason, String actorEmail);

    /**
     * Issues an official credit note against a paid or partially paid invoice.
     * Preserves original invoice immutability, creates corrective snapshot,
     * and records financial credit movement.
     */
    InvoiceEntity issueCreditNote(Long originalInvoiceId, BigDecimal creditAmount, String reason, String actorEmail);

    /**
     * Generates or retrieves the PDF binary stream for an invoice.
     */
    byte[] getOrGenerateInvoicePdf(Long invoiceId);

    /**
     * Re-renders the PDF document deterministically from the immutable persisted snapshot.
     */
    InvoiceEntity regenerateInvoicePdf(Long invoiceId, String actorEmail);

    /**
     * Calculates platform-wide invoice KPIs and metrics.
     */
    InvoiceMetricsDto getInvoiceMetrics();

    /**
     * Converts entity to enriched response DTO.
     */
    InvoiceResponseDto toResponseDto(InvoiceEntity invoice, boolean includeLines);

    /**
     * Retrieves filtered invoices for administrative consoles.
     */
    List<InvoiceResponseDto> getFilteredInvoices(String statusStr, String paymentStatusStr, String search);

    /**
     * Retrieves customer invoices with tenant isolation.
     */
    List<InvoiceResponseDto> getCustomerInvoices(Long billingAccountId, Long companyId, Long userId);

    /**
     * Retrieves single invoice by ID with line items.
     */
    InvoiceResponseDto getInvoiceDetail(Long invoiceId);

    /**
     * Retrieves invoice by number.
     */
    InvoiceResponseDto getInvoiceDetailByNumber(String invoiceNumber);
}
