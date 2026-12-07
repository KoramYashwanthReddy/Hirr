package com.hyrrapp.modules.billing.invoice.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.billing.dto.invoice.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.InvoiceDeliveryRepository;
import com.hyrrapp.modules.billing.repository.InvoiceDocumentRepository;
import com.hyrrapp.modules.billing.repository.InvoiceLineRepository;
import com.hyrrapp.modules.billing.repository.InvoiceRepository;
import com.hyrrapp.modules.billing.service.BillingSecurityAuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class InvoiceDocumentManagementServiceImpl implements InvoiceDocumentManagementService {

    private final InvoiceRepository invoiceRepository;
    private final InvoiceLineRepository invoiceLineRepository;
    private final InvoiceDocumentRepository documentRepository;
    private final InvoiceDeliveryRepository deliveryRepository;
    private final InvoiceStorageService storageService;
    private final InvoicePdfGenerator pdfGenerator;
    private final InvoiceSnapshotService snapshotService;
    private final ObjectMapper objectMapper;

    @Autowired(required = false)
    private BillingSecurityAuditService auditService;

    @Override
    @Transactional
    public InvoiceDocumentEntity ensureDocumentGenerated(InvoiceEntity requestedInvoice, String actor) {
        if (requestedInvoice == null) {
            throw new IllegalArgumentException("Cannot generate document for null invoice");
        }

        Long invoiceId = requestedInvoice.getId();
        // The invoice is the stable aggregate root. Locking it also serializes
        // the first document creation, when there is no child row to lock yet.
        InvoiceEntity invoice = invoiceRepository.findByIdForUpdate(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + invoiceId));

        // Check if a document already exists and is stored
        List<InvoiceDocumentEntity> lockedDocuments = documentRepository.findByInvoiceIdForUpdate(invoice.getId());
        Optional<InvoiceDocumentEntity> latestOpt = lockedDocuments.stream().findFirst();
        if (latestOpt.isPresent()) {
            InvoiceDocumentEntity doc = latestOpt.get();
            if (doc.getStatus() == InvoiceDocumentStatus.STORED && storageService.exists(doc.getStorageReference())) {
                log.info("Document already stored for invoice {}: {}", invoice.getInvoiceNumber(), doc.getStorageReference());
                return doc;
            }
        }

        int version = latestOpt.map(d -> d.getDocumentVersion()).orElse(1);
        InvoiceDocumentEntity doc = latestOpt.orElseGet(() -> InvoiceDocumentEntity.builder()
                .invoiceId(invoice.getId())
                .documentVersion(version)
                .documentType("INVOICE_PDF")
                .templateVersion("v1.4")
                .status(InvoiceDocumentStatus.PENDING_GENERATION)
                .build());

        doc.setStatus(InvoiceDocumentStatus.GENERATING);
        doc = documentRepository.saveAndFlush(doc);

        try {
            InvoiceFinancialSnapshotDto snapshot = resolveSnapshot(invoice);
            byte[] pdfBytes = pdfGenerator.generatePdf(snapshot);
            String sha256 = calculateSha256(pdfBytes);

            doc.setFileSize((long) pdfBytes.length);
            doc.setChecksumSha256(sha256);
            doc.setGeneratedAt(LocalDateTime.now());
            doc.setGeneratedBy(actor != null ? actor : "SYSTEM");

            // Attempt storage
            try {
                String storageRef = storageService.storeDocument(invoice.getInvoiceNumber(), version, pdfBytes);
                doc.setStorageReference(storageRef);
                doc.setStatus(InvoiceDocumentStatus.STORED);
                doc.setErrorMessage(null);
                doc.setErrorCategory(null);

                // Update invoice metadata
                invoice.setDocumentStatus(InvoiceDocumentStatus.GENERATED);
                invoice.setPdfUrl(storageRef);
                invoice.setDocumentGeneratedAt(LocalDateTime.now());
                invoice.setDocumentHash(sha256);
                invoiceRepository.save(invoice);

                recordAudit(actor, "INVOICE_DOCUMENT_STORED", invoice.getId().toString(), "SUCCESS",
                        "Stored invoice PDF document " + invoice.getInvoiceNumber() + " at " + storageRef, null);
            } catch (Exception storageEx) {
                log.error("Failed to store generated PDF for invoice {}: {}", invoice.getInvoiceNumber(), storageEx.getMessage());
                doc.setStatus(InvoiceDocumentStatus.STORAGE_FAILED);
                doc.setErrorMessage(storageEx.getMessage());
                doc.setErrorCategory("STORAGE_IO_ERROR");
                recordAudit(actor, "INVOICE_DOCUMENT_STORAGE_FAILED", invoice.getId().toString(), "FAILURE",
                        "Storage failed for invoice " + invoice.getInvoiceNumber(), storageEx.getMessage());
            }

            return documentRepository.save(doc);
        } catch (Exception genEx) {
            log.error("PDF generation failed for invoice {}: {}", invoice.getInvoiceNumber(), genEx.getMessage(), genEx);
            doc.setStatus(InvoiceDocumentStatus.GENERATION_FAILED);
            doc.setErrorMessage(genEx.getMessage());
            doc.setErrorCategory("PDF_RENDER_ERROR");
            recordAudit(actor, "INVOICE_DOCUMENT_GENERATION_FAILED", invoice.getId().toString(), "FAILURE",
                    "PDF generation failed for invoice " + invoice.getInvoiceNumber(), genEx.getMessage());
            return documentRepository.save(doc);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public InvoiceDocumentEntity getLatestDocument(Long invoiceId) {
        return documentRepository.findTopByInvoiceIdOrderByDocumentVersionDesc(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("No document found for invoice ID: " + invoiceId));
    }

    @Override
    @Transactional(readOnly = true)
    public InvoiceDocumentEntity getDocumentByVersion(Long invoiceId, Integer version) {
        return documentRepository.findByInvoiceIdAndDocumentVersion(invoiceId, version)
                .orElseThrow(() -> new ResourceNotFoundException("Document version " + version + " not found for invoice ID: " + invoiceId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<InvoiceDocumentResponseDto> getDocumentHistory(Long invoiceId) {
        InvoiceEntity invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + invoiceId));

        return documentRepository.findByInvoiceIdOrderByDocumentVersionDesc(invoiceId).stream()
                .map(doc -> toResponseDto(doc, invoice.getInvoiceNumber()))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public InvoiceDocumentEntity regenerateDocument(Long invoiceId, InvoiceRegenerateRequestDto request, String actor) {
        InvoiceEntity invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + invoiceId));

        if (invoice.getStatus() == InvoiceStatus.VOID) {
            throw new BadRequestException("Cannot regenerate document for a voided invoice");
        }

        List<InvoiceDocumentEntity> existingDocs = documentRepository.findByInvoiceIdOrderByDocumentVersionDesc(invoiceId);
        int nextVersion = existingDocs.isEmpty() ? 1 : existingDocs.get(0).getDocumentVersion() + 1;

        // If forceRegenerate is true and latest doc failed or corrupted, we can reuse latest version or increment
        String templateVer = request != null && request.getTemplateVersion() != null && !request.getTemplateVersion().isBlank()
                ? request.getTemplateVersion() : "v1.4";

        InvoiceDocumentEntity newDoc = InvoiceDocumentEntity.builder()
                .invoiceId(invoiceId)
                .documentVersion(nextVersion)
                .documentType("INVOICE_PDF")
                .templateVersion(templateVer)
                .status(InvoiceDocumentStatus.GENERATING)
                .generatedBy(actor != null ? actor : "ADMIN")
                .build();
        newDoc = documentRepository.saveAndFlush(newDoc);

        try {
            // Strictly render from immutable snapshot - NEVER recalculate prices
            InvoiceFinancialSnapshotDto snapshot = resolveSnapshot(invoice);
            byte[] pdfBytes = pdfGenerator.generatePdf(snapshot);
            String sha256 = calculateSha256(pdfBytes);

            String storageRef = storageService.storeDocument(invoice.getInvoiceNumber(), nextVersion, pdfBytes);

            newDoc.setStorageReference(storageRef);
            newDoc.setFileSize((long) pdfBytes.length);
            newDoc.setChecksumSha256(sha256);
            newDoc.setStatus(InvoiceDocumentStatus.STORED);
            newDoc.setGeneratedAt(LocalDateTime.now());
            newDoc = documentRepository.save(newDoc);

            // Mark previous active document versions as RETIRED
            for (InvoiceDocumentEntity priorDoc : existingDocs) {
                if (priorDoc.getStatus() == InvoiceDocumentStatus.STORED) {
                    priorDoc.setStatus(InvoiceDocumentStatus.RETIRED);
                    documentRepository.save(priorDoc);
                }
            }

            invoice.setPdfUrl(storageRef);
            invoice.setDocumentGeneratedAt(LocalDateTime.now());
            invoice.setDocumentHash(sha256);
            invoice.setDocumentStatus(InvoiceDocumentStatus.GENERATED);
            invoiceRepository.save(invoice);

            String reason = request != null && request.getReason() != null ? request.getReason() : "Administrative document regeneration";
            recordAudit(actor, "INVOICE_DOCUMENT_REGENERATED", invoiceId.toString(), "SUCCESS",
                    "Regenerated document v" + nextVersion + " for invoice " + invoice.getInvoiceNumber() + ". Reason: " + reason, null);

            log.info("Regenerated document v{} for invoice {}: {}", nextVersion, invoice.getInvoiceNumber(), storageRef);
            return newDoc;
        } catch (Exception e) {
            log.error("Failed to regenerate document for invoice {}: {}", invoice.getInvoiceNumber(), e.getMessage(), e);
            newDoc.setStatus(InvoiceDocumentStatus.GENERATION_FAILED);
            newDoc.setErrorMessage(e.getMessage());
            newDoc.setErrorCategory("REGENERATION_ERROR");
            return documentRepository.save(newDoc);
        }
    }

    @Override
    @Transactional
    public InvoiceDocumentEntity retryDocumentStorage(Long invoiceId, String actor) {
        InvoiceEntity invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + invoiceId));

        InvoiceDocumentEntity doc = documentRepository.findByInvoiceIdForUpdate(invoiceId).stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("No document found to retry storage"));

        try {
            InvoiceFinancialSnapshotDto snapshot = resolveSnapshot(invoice);
            byte[] pdfBytes = pdfGenerator.generatePdf(snapshot);
            String storageRef = storageService.storeDocument(invoice.getInvoiceNumber(), doc.getDocumentVersion(), pdfBytes);

            doc.setStorageReference(storageRef);
            doc.setFileSize((long) pdfBytes.length);
            doc.setChecksumSha256(calculateSha256(pdfBytes));
            doc.setStatus(InvoiceDocumentStatus.STORED);
            doc.setErrorMessage(null);
            doc.setErrorCategory(null);
            doc = documentRepository.save(doc);

            invoice.setPdfUrl(storageRef);
            invoice.setDocumentStatus(InvoiceDocumentStatus.GENERATED);
            invoiceRepository.save(invoice);

            recordAudit(actor, "INVOICE_DOCUMENT_STORAGE_RETRIED", invoiceId.toString(), "SUCCESS",
                    "Storage retried successfully for invoice " + invoice.getInvoiceNumber(), null);
            return doc;
        } catch (Exception e) {
            log.error("Retry storage failed for invoice {}: {}", invoice.getInvoiceNumber(), e.getMessage());
            doc.setStatus(InvoiceDocumentStatus.STORAGE_FAILED);
            doc.setErrorMessage(e.getMessage());
            return documentRepository.save(doc);
        }
    }

    @Override
    @Transactional
    public byte[] getDocumentBytesForDownload(Long invoiceId, String actorEmail, String actorRole) {
        InvoiceEntity invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + invoiceId));

        InvoiceDocumentEntity doc = ensureDocumentGenerated(invoice, actorEmail);

        if (doc.getStatus() == InvoiceDocumentStatus.STORED && doc.getStorageReference() != null
                && storageService.verifyIntegrity(doc.getStorageReference(), doc.getChecksumSha256())) {
            recordAudit(actorEmail, "INVOICE_DOCUMENT_DOWNLOADED", invoiceId.toString(), "SUCCESS",
                    "Downloaded invoice PDF " + invoice.getInvoiceNumber() + " (v" + doc.getDocumentVersion() + ")", null);
            return storageService.retrieveDocument(doc.getStorageReference());
        }

        recordAudit(actorEmail, "INVOICE_DOCUMENT_INTEGRITY_FAILED", invoiceId.toString(), "WARNING",
                "Stored invoice PDF failed availability or checksum verification; regeneration required", null);
        InvoiceDocumentEntity restored = retryDocumentStorage(invoiceId, actorEmail);
        if (restored.getStatus() != InvoiceDocumentStatus.STORED || restored.getStorageReference() == null
                || !storageService.verifyIntegrity(restored.getStorageReference(), restored.getChecksumSha256())) {
            throw new IllegalStateException("Invoice document is temporarily unavailable; integrity verification failed");
        }

        recordAudit(actorEmail, "INVOICE_DOCUMENT_DOWNLOADED", invoiceId.toString(), "SUCCESS",
                "Downloaded restored invoice PDF " + invoice.getInvoiceNumber() + " (v" + restored.getDocumentVersion() + ")", null);
        return storageService.retrieveDocument(restored.getStorageReference());
    }

    @Override
    @Transactional(readOnly = true)
    public InvoiceIntegrityCheckResponseDto verifyDocumentIntegrity(Long invoiceId) {
        InvoiceEntity invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + invoiceId));

        Optional<InvoiceDocumentEntity> docOpt = documentRepository.findTopByInvoiceIdOrderByDocumentVersionDesc(invoiceId);
        if (docOpt.isEmpty()) {
            return InvoiceIntegrityCheckResponseDto.builder()
                    .invoiceId(invoiceId)
                    .invoiceNumber(invoice.getInvoiceNumber())
                    .documentVersion(0)
                    .snapshotHash(invoice.getDocumentHash())
                    .storedDocumentHash(null)
                    .filePresent(false)
                    .integrityValid(false)
                    .checkedAt(LocalDateTime.now())
                    .details("No document entity exists for invoice")
                    .build();
        }

        InvoiceDocumentEntity doc = docOpt.get();
        boolean filePresent = doc.getStorageReference() != null && storageService.exists(doc.getStorageReference());
        String storedFileHash = null;
        boolean hashMatches = false;

        if (filePresent) {
            try {
                byte[] bytes = storageService.retrieveDocument(doc.getStorageReference());
                storedFileHash = calculateSha256(bytes);
                hashMatches = storedFileHash.equalsIgnoreCase(doc.getChecksumSha256());
            } catch (Exception e) {
                log.error("Integrity check could not read file {}: {}", doc.getStorageReference(), e.getMessage());
            }
        }

        boolean valid = filePresent && hashMatches;
        String details = valid ? "Document integrity verified: SHA-256 matched storage and database metadata."
                : (!filePresent ? "Document file missing from storage." : "Checksum mismatch between stored file and database record.");

        if (!valid) {
            recordAudit("SYSTEM", "INVOICE_DOCUMENT_INTEGRITY_FAILED", invoiceId.toString(), "WARNING",
                    "Integrity check failed for " + invoice.getInvoiceNumber() + ": " + details, null);
        }

        return InvoiceIntegrityCheckResponseDto.builder()
                .invoiceId(invoiceId)
                .invoiceNumber(invoice.getInvoiceNumber())
                .documentVersion(doc.getDocumentVersion())
                .snapshotHash(invoice.getDocumentHash())
                .storedDocumentHash(storedFileHash)
                .filePresent(filePresent)
                .integrityValid(valid)
                .checkedAt(LocalDateTime.now())
                .details(details)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public InvoiceDocumentMetricsDto getDocumentMetrics() {
        long totalDocs = documentRepository.count();
        long generated = documentRepository.countByStatus(InvoiceDocumentStatus.STORED)
                + documentRepository.countByStatus(InvoiceDocumentStatus.GENERATED);
        long awaiting = documentRepository.countByStatus(InvoiceDocumentStatus.PENDING_GENERATION)
                + documentRepository.countByStatus(InvoiceDocumentStatus.GENERATING)
                + documentRepository.countByStatus(InvoiceDocumentStatus.PENDING);
        long genFailed = documentRepository.countByStatus(InvoiceDocumentStatus.GENERATION_FAILED)
                + documentRepository.countByStatus(InvoiceDocumentStatus.FAILED);
        long storageFailed = documentRepository.countByStatus(InvoiceDocumentStatus.STORAGE_FAILED);

        long queued = deliveryRepository.countByDeliveryStatus(InvoiceDeliveryStatus.QUEUED);
        long sent = deliveryRepository.countByDeliveryStatus(InvoiceDeliveryStatus.SENT)
                + deliveryRepository.countByDeliveryStatus(InvoiceDeliveryStatus.DELIVERED);
        long delivFailed = deliveryRepository.countByDeliveryStatus(InvoiceDeliveryStatus.FAILED);
        long retriesPending = deliveryRepository.countByDeliveryStatus(InvoiceDeliveryStatus.RETRY_PENDING);

        return InvoiceDocumentMetricsDto.builder()
                .totalDocuments(totalDocs)
                .documentsGenerated(generated)
                .documentsAwaitingGeneration(awaiting)
                .generationFailures(genFailed)
                .storageFailures(storageFailed)
                .deliveryQueued(queued)
                .deliverySent(sent)
                .deliveryFailures(delivFailed)
                .pendingDeliveryRetries(retriesPending)
                .integrityMismatches(0) // baseline live query
                .build();
    }

    @Override
    public InvoiceDocumentResponseDto toResponseDto(InvoiceDocumentEntity doc, String invoiceNumber) {
        if (doc == null) return null;
        return InvoiceDocumentResponseDto.builder()
                .id(doc.getId())
                .invoiceId(doc.getInvoiceId())
                .invoiceNumber(invoiceNumber)
                .documentType(doc.getDocumentType())
                .documentVersion(doc.getDocumentVersion())
                .status(doc.getStatus())
                .storageProvider(doc.getStorageProvider())
                .storageReference(doc.getStorageReference())
                .mimeType(doc.getMimeType())
                .fileSize(doc.getFileSize())
                .checksumSha256(doc.getChecksumSha256())
                .generatedAt(doc.getGeneratedAt())
                .generatedBy(doc.getGeneratedBy())
                .templateVersion(doc.getTemplateVersion())
                .errorMessage(doc.getErrorMessage())
                .errorCategory(doc.getErrorCategory())
                .downloadUrl("/api/v1/billing/customer/invoices/" + doc.getInvoiceId() + "/download")
                .build();
    }

    private InvoiceFinancialSnapshotDto resolveSnapshot(InvoiceEntity invoice) {
        if (invoice.getSnapshotJson() != null && !invoice.getSnapshotJson().isBlank()) {
            return snapshotService.deserializeSnapshot(invoice.getSnapshotJson());
        }
        // Build on-the-fly snapshot if legacy invoice missing snapshot_json
        List<InvoiceLineEntity> lines = invoiceLineRepository.findByInvoiceIdOrderByLineNumberAsc(invoice.getId());
        InvoiceFinancialSnapshotDto built = snapshotService.createSnapshot(invoice, lines);
        invoice.setSnapshotJson(snapshotService.serializeSnapshot(built));
        invoiceRepository.save(invoice);
        return built;
    }

    private String calculateSha256(byte[] data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(data);
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm missing", e);
        }
    }

    private void recordAudit(String actor, String action, String targetId, String outcome, String summary, String reason) {
        if (auditService != null) {
            try {
                auditService.recordAuditEvent(
                        actor != null ? actor : "SYSTEM",
                        "BILLING_SERVICE",
                        action,
                        "InvoiceDocument",
                        targetId,
                        outcome,
                        "INFO",
                        summary,
                        reason,
                        "127.0.0.1",
                        UUID.randomUUID().toString(),
                        "{}"
                );
            } catch (Exception e) {
                log.warn("Failed to write audit log for {}: {}", action, e.getMessage());
            }
        }
    }
}
