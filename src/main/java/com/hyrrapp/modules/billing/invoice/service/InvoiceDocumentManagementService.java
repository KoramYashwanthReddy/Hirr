package com.hyrrapp.modules.billing.invoice.service;

import com.hyrrapp.modules.billing.dto.invoice.*;
import com.hyrrapp.modules.billing.entity.InvoiceDocumentEntity;
import com.hyrrapp.modules.billing.entity.InvoiceEntity;

import java.util.List;

public interface InvoiceDocumentManagementService {

    /**
     * Ensures an invoice document is generated and stored for the given invoice.
     * Idempotent: returns existing stored document if already generated.
     */
    InvoiceDocumentEntity ensureDocumentGenerated(InvoiceEntity invoice, String actor);

    /**
     * Retrieves the latest document entity for an invoice.
     */
    InvoiceDocumentEntity getLatestDocument(Long invoiceId);

    /**
     * Retrieves document entity by specific version.
     */
    InvoiceDocumentEntity getDocumentByVersion(Long invoiceId, Integer version);

    /**
     * Retrieves all document versions for an invoice.
     */
    List<InvoiceDocumentResponseDto> getDocumentHistory(Long invoiceId);

    /**
     * Regenerates an invoice PDF document strictly from the immutable financial snapshot.
     */
    InvoiceDocumentEntity regenerateDocument(Long invoiceId, InvoiceRegenerateRequestDto request, String actor);

    /**
     * Retries storage for a document in STORAGE_FAILED state.
     */
    InvoiceDocumentEntity retryDocumentStorage(Long invoiceId, String actor);

    /**
     * Retrieves the raw PDF binary bytes for download, generating or retrieving from storage as needed.
     */
    byte[] getDocumentBytesForDownload(Long invoiceId, String actorEmail, String actorRole);

    /**
     * Verifies cryptographic integrity of the document against storage and snapshot hash.
     */
    InvoiceIntegrityCheckResponseDto verifyDocumentIntegrity(Long invoiceId);

    /**
     * Retrieves operational metrics across all invoice documents and deliveries.
     */
    InvoiceDocumentMetricsDto getDocumentMetrics();

    /**
     * Converts an entity to response DTO.
     */
    InvoiceDocumentResponseDto toResponseDto(InvoiceDocumentEntity entity, String invoiceNumber);
}
