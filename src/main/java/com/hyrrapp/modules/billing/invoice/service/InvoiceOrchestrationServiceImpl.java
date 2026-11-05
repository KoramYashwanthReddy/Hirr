package com.hyrrapp.modules.billing.invoice.service;

import com.hyrrapp.modules.billing.dto.invoice.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.BillingAuditLogRepository;
import com.hyrrapp.modules.billing.repository.InvoiceLineRepository;
import com.hyrrapp.modules.billing.repository.InvoiceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class InvoiceOrchestrationServiceImpl implements InvoiceOrchestrationService {

    private final InvoiceRepository invoiceRepository;
    private final InvoiceLineRepository invoiceLineRepository;
    private final InvoiceNumberGeneratorService invoiceNumberGenerator;
    private final InvoiceCalculationService calculationService;
    private final InvoiceSnapshotService snapshotService;
    private final InvoicePdfGenerator pdfGenerator;
    private final BillingAuditLogRepository auditLogRepository;

    @Autowired(required = false)
    private InvoiceDocumentManagementService documentManagementService;
    @Autowired(required = false)
    private InvoiceDocumentDeliveryService deliveryService;

    @Autowired(required = false)
    private com.hyrrapp.modules.billing.ledger.service.FinancialLedgerPostingService financialLedgerPostingService;

    @Autowired(required = false)
    private com.hyrrapp.modules.billing.outbox.BillingTransactionalOutboxService billingOutboxService;

    public void setBillingTransactionalOutboxService(com.hyrrapp.modules.billing.outbox.BillingTransactionalOutboxService billingOutboxService) {
        this.billingOutboxService = billingOutboxService;
    }

    @Override
    @Transactional
    public InvoiceEntity generateOrGetInvoice(InvoiceGenerationRequestDto request, String actorEmail) {
        log.info("Processing invoice generation for event {} (type {})",
                request.getBusinessEventId(), request.getBillingEventType());

        // 1. Check idempotency key if supplied
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            Optional<InvoiceEntity> existingByKey = invoiceRepository.findByIdempotencyKey(request.getIdempotencyKey().trim());
            if (existingByKey.isPresent()) {
                log.info("Idempotent hit: Invoice {} already exists for idempotency key {}",
                        existingByKey.get().getInvoiceNumber(), request.getIdempotencyKey());
                return existingByKey.get();
            }
        }

        // 2. Check business event idempotency
        if (request.getBillingEventType() != null && request.getBusinessEventId() != null
                && !request.getBusinessEventId().isBlank()) {
            Optional<InvoiceEntity> existingByEvent = invoiceRepository.findByBillingEventTypeAndBusinessEventId(
                    request.getBillingEventType().trim(), request.getBusinessEventId().trim());
            if (existingByEvent.isPresent()) {
                log.info("Idempotent hit: Invoice {} already exists for event {} / {}",
                        existingByEvent.get().getInvoiceNumber(), request.getBillingEventType(), request.getBusinessEventId());
                return existingByEvent.get();
            }
        }

        // 3. Fallback check for transaction-based invoicing
        if (request.getTransactionId() != null) {
            Optional<InvoiceEntity> existingByTx = invoiceRepository.findByTransactionId(request.getTransactionId());
            if (existingByTx.isPresent()) {
                log.info("Idempotent hit: Invoice {} already exists for transaction {}",
                        existingByTx.get().getInvoiceNumber(), request.getTransactionId());
                return existingByTx.get();
            }
        }

        // 4. Generate sequential, atomic invoice number
        String invoiceNumber = invoiceNumberGenerator.generateNextInvoiceNumber();

        // 5. Calculate authoritative figures & construct entities
        InvoiceCalculationService.CalculationResult calc = calculationService.calculateAndBuildInvoice(request, invoiceNumber);
        InvoiceEntity invoice = calc.invoice();
        List<InvoiceLineEntity> lines = calc.lines();

        if (request.isAutoFinalize()) {
            invoice.setStatus(InvoiceStatus.FINALIZED);
        } else {
            invoice.setStatus(InvoiceStatus.DRAFT);
        }

        // Save invoice entity first to obtain generated ID
        InvoiceEntity savedInvoice = invoiceRepository.save(invoice);

        // Assign invoice ID and persist lines
        for (InvoiceLineEntity line : lines) {
            line.setInvoiceId(savedInvoice.getId());
        }
        List<InvoiceLineEntity> savedLines = invoiceLineRepository.saveAll(lines);

        // 6. Build and store immutable financial snapshot
        InvoiceFinancialSnapshotDto snapshot = snapshotService.createSnapshot(savedInvoice, savedLines);
        String snapshotJson = snapshotService.serializeSnapshot(snapshot);
        savedInvoice.setSnapshotJson(snapshotJson);

        // 7. Render document if requested
        if (request.isGeneratePdf()) {
            try {
                byte[] pdfBytes = pdfGenerator.generatePdf(snapshot);
                String sha256 = snapshotService.computeSha256(pdfBytes);
                savedInvoice.setDocumentHash(sha256);
                savedInvoice.setDocumentStatus(InvoiceDocumentStatus.GENERATED);
                savedInvoice.setDocumentGeneratedAt(LocalDateTime.now());
                savedInvoice.setDocumentGenerationError(null);
                log.info("Generated PDF for invoice {} (SHA-256: {})", invoiceNumber, sha256);
            } catch (Exception ex) {
                log.error("Failed to generate PDF document for invoice {}: {}", invoiceNumber, ex.getMessage());
                savedInvoice.setDocumentStatus(InvoiceDocumentStatus.FAILED);
                savedInvoice.setDocumentGenerationError(ex.getMessage());
            }
        } else {
            savedInvoice.setDocumentStatus(InvoiceDocumentStatus.PENDING);
        }

        savedInvoice = invoiceRepository.save(savedInvoice);

        if (billingOutboxService != null) {
            try {
                billingOutboxService.publishInvoiceFinalized(savedInvoice, actorEmail);
            } catch (Exception ex) {
                log.warn("Failed to publish invoice finalized outbox event: {}", ex.getMessage());
            }
        }

        // Audit Trail
        logAudit(actorEmail, "GENERATE_INVOICE", "Invoice", savedInvoice.getId().toString(),
                "Generated invoice " + invoiceNumber + " for amount " + savedInvoice.getCurrency() + " " + savedInvoice.getTotalAmount(),
                "Event: " + savedInvoice.getBillingEventType() + ", Ref: " + savedInvoice.getBusinessEventId());

        // Module 23: Document Storage & Automated Delivery Pipeline
        if (documentManagementService != null) {
            try {
                InvoiceDocumentEntity doc = documentManagementService.ensureDocumentGenerated(savedInvoice, actorEmail);
                if (deliveryService != null) {
                    deliveryService.queueInvoiceDelivery(savedInvoice, doc, InvoiceDeliveryTriggerType.AUTOMATIC, actorEmail);
                }
            } catch (Exception docEx) {
                log.warn("Non-blocking document generation or delivery error for invoice {}: {}", invoiceNumber, docEx.getMessage());
            }
        }

        return savedInvoice;
    }

    @Override
    @Transactional
    public InvoiceEntity markInvoicePaid(Long invoiceId, Long transactionId, BigDecimal amountPaid, String actorEmail) {
        InvoiceEntity invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new IllegalArgumentException("Invoice not found: " + invoiceId));

        if (invoice.getStatus() == InvoiceStatus.VOID) {
            throw new IllegalStateException("Cannot record payment for voided invoice " + invoice.getInvoiceNumber());
        }

        BigDecimal payment = amountPaid != null ? amountPaid.setScale(2, RoundingMode.HALF_UP) : invoice.getTotalAmount();
        BigDecimal currentPaid = invoice.getAmountPaid() != null ? invoice.getAmountPaid() : BigDecimal.ZERO;
        BigDecimal newAmountPaid = currentPaid.add(payment);

        invoice.setAmountPaid(newAmountPaid);
        if (transactionId != null) {
            invoice.setTransactionId(transactionId);
        }

        BigDecimal refunded = invoice.getAmountRefunded() != null ? invoice.getAmountRefunded() : BigDecimal.ZERO;
        BigDecimal due = invoice.getTotalAmount().subtract(newAmountPaid).add(refunded);
        if (due.compareTo(BigDecimal.ZERO) < 0) {
            due = BigDecimal.ZERO;
        }
        invoice.setAmountDue(due);

        if (due.compareTo(BigDecimal.ZERO) == 0) {
            invoice.setStatus(InvoiceStatus.PAID);
            invoice.setPaymentStatus("PAID");
        } else {
            invoice.setStatus(InvoiceStatus.PARTIALLY_PAID);
            invoice.setPaymentStatus("PARTIALLY_PAID");
        }

        InvoiceEntity updated = invoiceRepository.save(invoice);

        logAudit(actorEmail, "MARK_INVOICE_PAID", "Invoice", invoiceId.toString(),
                "Recorded payment of " + invoice.getCurrency() + " " + payment + " for invoice " + invoice.getInvoiceNumber() + ". Remaining due: " + due,
                null);

        return updated;
    }

    @Override
    @Transactional
    public InvoiceEntity recordInvoiceRefund(Long invoiceId, BigDecimal refundAmount, String refundReason, String actorEmail) {
        InvoiceEntity invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new IllegalArgumentException("Invoice not found: " + invoiceId));

        BigDecimal ref = refundAmount != null ? refundAmount.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        BigDecimal currentRefunded = invoice.getAmountRefunded() != null ? invoice.getAmountRefunded() : BigDecimal.ZERO;
        BigDecimal newRefunded = currentRefunded.add(ref);

        invoice.setAmountRefunded(newRefunded);

        BigDecimal paid = invoice.getAmountPaid() != null ? invoice.getAmountPaid() : BigDecimal.ZERO;
        BigDecimal due = invoice.getTotalAmount().subtract(paid).add(newRefunded);
        if (due.compareTo(BigDecimal.ZERO) < 0) {
            due = BigDecimal.ZERO;
        }
        invoice.setAmountDue(due);

        if (newRefunded.compareTo(paid) >= 0 && paid.compareTo(BigDecimal.ZERO) > 0) {
            invoice.setPaymentStatus("REFUNDED");
        } else if (newRefunded.compareTo(BigDecimal.ZERO) > 0) {
            invoice.setPaymentStatus("PARTIALLY_REFUNDED");
        }

        InvoiceEntity updated = invoiceRepository.save(invoice);

        logAudit(actorEmail, "RECORD_INVOICE_REFUND", "Invoice", invoiceId.toString(),
                "Recorded refund of " + invoice.getCurrency() + " " + ref + " against invoice " + invoice.getInvoiceNumber() + ". Total refunded: " + newRefunded,
                refundReason);

        return updated;
    }

    @Override
    @Transactional
    public InvoiceEntity voidInvoice(Long invoiceId, String reason, String actorEmail) {
        InvoiceEntity invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new IllegalArgumentException("Invoice not found: " + invoiceId));

        if (invoice.getStatus() == InvoiceStatus.VOID) {
            throw new IllegalStateException("Invoice " + invoice.getInvoiceNumber() + " is already voided.");
        }

        if ("PAID".equalsIgnoreCase(invoice.getPaymentStatus()) && invoice.getStatus() == InvoiceStatus.PAID) {
            throw new IllegalStateException("Paid invoice " + invoice.getInvoiceNumber() + " cannot be voided directly without issuing a refund first.");
        }

        invoice.setStatus(InvoiceStatus.VOID);
        invoice.setPaymentStatus("VOIDED");
        invoice.setVoidReason(reason != null ? reason : "Administrative void operation");
        invoice.setVoidedAt(LocalDateTime.now());
        invoice.setVoidedBy(actorEmail != null ? actorEmail : "admin@hyrrapp.com");

        InvoiceEntity updated = invoiceRepository.save(invoice);

        logAudit(actorEmail, "VOID_INVOICE", "Invoice", invoiceId.toString(),
                "Voided invoice " + invoice.getInvoiceNumber() + ". Reason: " + reason,
                reason);

        return updated;
    }

    @Override
    @Transactional
    public InvoiceEntity issueCreditNote(Long originalInvoiceId, BigDecimal creditAmount, String reason, String actorEmail) {
        InvoiceEntity originalInvoice = invoiceRepository.findById(originalInvoiceId)
                .orElseThrow(() -> new IllegalArgumentException("Original invoice not found: " + originalInvoiceId));

        if (originalInvoice.getStatus() == InvoiceStatus.VOID) {
            throw new IllegalStateException("Cannot issue credit note against voided invoice " + originalInvoice.getInvoiceNumber());
        }

        BigDecimal settled = originalInvoice.getAmountPaid() != null ? originalInvoice.getAmountPaid() : BigDecimal.ZERO;
        BigDecimal alreadyRefunded = originalInvoice.getAmountRefunded() != null ? originalInvoice.getAmountRefunded() : BigDecimal.ZERO;
        BigDecimal maxCreditable = settled.subtract(alreadyRefunded);
        if (maxCreditable.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException("Invoice " + originalInvoice.getInvoiceNumber() + " has no creditable settled balance remaining");
        }

        BigDecimal credit = (creditAmount != null && creditAmount.compareTo(BigDecimal.ZERO) > 0)
                ? creditAmount.setScale(2, RoundingMode.HALF_UP)
                : maxCreditable;

        if (credit.compareTo(maxCreditable) > 0) {
            throw new IllegalArgumentException("Requested credit note amount " + credit + " exceeds maximum creditable amount " + maxCreditable);
        }

        String creditNoteNumber = "CN-" + LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMM")) + "-" +
                String.format("%05d", (System.currentTimeMillis() % 100000));

        BigDecimal taxRate = originalInvoice.getTaxRate() != null ? originalInvoice.getTaxRate() : BigDecimal.ZERO;
        BigDecimal divisor = BigDecimal.ONE.add(taxRate.divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP));
        BigDecimal taxableCredit = credit.divide(divisor, 2, RoundingMode.HALF_UP);
        BigDecimal taxCredit = credit.subtract(taxableCredit);

        InvoiceEntity creditNote = InvoiceEntity.builder()
                .invoiceNumber(creditNoteNumber)
                .billingAccountId(originalInvoice.getBillingAccountId())
                .companyId(originalInvoice.getCompanyId())
                .userId(originalInvoice.getUserId())
                .transactionId(originalInvoice.getTransactionId())
                .subscriptionId(originalInvoice.getSubscriptionId())
                .billingEventType("CREDIT_NOTE")
                .businessEventId("CN-ORIG-" + originalInvoice.getId())
                .status(InvoiceStatus.ISSUED)
                .paymentStatus("SETTLED")
                .invoiceDate(LocalDateTime.now())
                .currency(originalInvoice.getCurrency())
                .subtotal(taxableCredit)
                .taxableSubtotal(taxableCredit)
                .taxRate(taxRate)
                .taxLabel(originalInvoice.getTaxLabel())
                .taxAmount(taxCredit)
                .totalAmount(credit)
                .amountPaid(credit)
                .amountRefunded(BigDecimal.ZERO)
                .amountDue(BigDecimal.ZERO)
                .customerName(originalInvoice.getCustomerName())
                .customerEmail(originalInvoice.getCustomerEmail())
                .billingAddress(originalInvoice.getBillingAddress())
                .customerTaxId(originalInvoice.getCustomerTaxId())
                .customerTaxStatus(originalInvoice.getCustomerTaxStatus())
                .sellerLegalName(originalInvoice.getSellerLegalName())
                .sellerTradeName(originalInvoice.getSellerTradeName())
                .sellerAddress(originalInvoice.getSellerAddress())
                .sellerTaxId(originalInvoice.getSellerTaxId())
                .sellerEmail(originalInvoice.getSellerEmail())
                .correctionType(InvoiceCorrectionType.CREDIT_NOTE)
                .correctedInvoiceId(originalInvoice.getId())
                .voidReason("Credit Note issued: " + reason)
                .pdfUrl("/api/v1/billing/customer/invoices/" + creditNoteNumber + "/download")
                .build();

        InvoiceEntity savedCreditNote = invoiceRepository.save(creditNote);

        InvoiceLineEntity creditLine = InvoiceLineEntity.builder()
                .invoiceId(savedCreditNote.getId())
                .lineNumber(1)
                .lineType("CREDIT_ADJUSTMENT")
                .productName("Credit Note Adjustment")
                .description("Credit note against invoice " + originalInvoice.getInvoiceNumber() + ". Reason: " + reason)
                .quantity(1)
                .unitPrice(taxableCredit)
                .grossAmount(taxableCredit)
                .taxableAmount(taxableCredit)
                .taxRate(taxRate)
                .taxAmount(taxCredit)
                .lineTotal(credit)
                .netTotal(credit)
                .currency(originalInvoice.getCurrency())
                .build();
        invoiceLineRepository.save(creditLine);

        InvoiceFinancialSnapshotDto snapshot = snapshotService.createSnapshot(savedCreditNote, List.of(creditLine));
        savedCreditNote.setSnapshotJson(snapshotService.serializeSnapshot(snapshot));
        invoiceRepository.save(savedCreditNote);

        recordInvoiceRefund(originalInvoice.getId(), credit, reason, actorEmail);

        if (financialLedgerPostingService != null && originalInvoice.getBillingAccountId() != null) {
            try {
                financialLedgerPostingService.postEntry(
                        originalInvoice.getBillingAccountId(),
                        FinancialLedgerAccountCategory.CUSTOMER_CREDIT,
                        FinancialLedgerEntryType.CREDIT_GRANTED,
                        FinancialLedgerDirection.CREDIT,
                        credit,
                        originalInvoice.getCurrency(),
                        "CN-POST-" + savedCreditNote.getInvoiceNumber(),
                        "CREDIT_NOTE",
                        savedCreditNote.getInvoiceNumber(),
                        "Credit Note issued against invoice " + originalInvoice.getInvoiceNumber(),
                        null,
                        null,
                        actorEmail
                );
            } catch (Exception ex) {
                log.warn("Failed to post credit ledger entry for credit note {}: {}", savedCreditNote.getInvoiceNumber(), ex.getMessage());
            }
        }

        logAudit(actorEmail, "ISSUE_CREDIT_NOTE", "Invoice", savedCreditNote.getId().toString(),
                "Issued credit note " + creditNoteNumber + " for amount " + credit + " against invoice " + originalInvoice.getInvoiceNumber(),
                reason);

        return savedCreditNote;
    }

    @Override
    @Transactional
    public byte[] getOrGenerateInvoicePdf(Long invoiceId) {
        InvoiceEntity invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new IllegalArgumentException("Invoice not found: " + invoiceId));

        InvoiceFinancialSnapshotDto snapshot = null;
        if (invoice.getSnapshotJson() != null && !invoice.getSnapshotJson().isBlank()) {
            snapshot = snapshotService.deserializeSnapshot(invoice.getSnapshotJson());
        }

        if (snapshot == null) {
            List<InvoiceLineEntity> lines = invoiceLineRepository.findByInvoiceIdOrderByLineNumberAsc(invoiceId);
            snapshot = snapshotService.createSnapshot(invoice, lines);
            invoice.setSnapshotJson(snapshotService.serializeSnapshot(snapshot));
            invoiceRepository.save(invoice);
        }

        byte[] pdfBytes = pdfGenerator.generatePdf(snapshot);

        if (invoice.getDocumentStatus() != InvoiceDocumentStatus.GENERATED) {
            invoice.setDocumentStatus(InvoiceDocumentStatus.GENERATED);
            invoice.setDocumentHash(snapshotService.computeSha256(pdfBytes));
            invoice.setDocumentGeneratedAt(LocalDateTime.now());
            invoice.setDocumentGenerationError(null);
            invoiceRepository.save(invoice);
        }

        return pdfBytes;
    }

    @Override
    @Transactional
    public InvoiceEntity regenerateInvoicePdf(Long invoiceId, String actorEmail) {
        InvoiceEntity invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new IllegalArgumentException("Invoice not found: " + invoiceId));

        try {
            InvoiceFinancialSnapshotDto snapshot;
            if (invoice.getSnapshotJson() != null && !invoice.getSnapshotJson().isBlank()) {
                snapshot = snapshotService.deserializeSnapshot(invoice.getSnapshotJson());
            } else {
                List<InvoiceLineEntity> lines = invoiceLineRepository.findByInvoiceIdOrderByLineNumberAsc(invoiceId);
                snapshot = snapshotService.createSnapshot(invoice, lines);
                invoice.setSnapshotJson(snapshotService.serializeSnapshot(snapshot));
            }

            byte[] pdfBytes = pdfGenerator.generatePdf(snapshot);
            String sha256 = snapshotService.computeSha256(pdfBytes);

            invoice.setDocumentHash(sha256);
            invoice.setDocumentStatus(InvoiceDocumentStatus.GENERATED);
            invoice.setDocumentGeneratedAt(LocalDateTime.now());
            invoice.setDocumentGenerationError(null);
            InvoiceEntity saved = invoiceRepository.save(invoice);

            logAudit(actorEmail, "REGENERATE_PDF", "Invoice", invoiceId.toString(),
                    "Regenerated PDF for invoice " + invoice.getInvoiceNumber() + " from immutable snapshot (SHA-256: " + sha256 + ")",
                    null);

            return saved;
        } catch (Exception ex) {
            log.error("Failed to regenerate PDF for invoice {}: {}", invoice.getInvoiceNumber(), ex.getMessage());
            invoice.setDocumentStatus(InvoiceDocumentStatus.FAILED);
            invoice.setDocumentGenerationError(ex.getMessage());
            return invoiceRepository.save(invoice);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public InvoiceMetricsDto getInvoiceMetrics() {
        long totalInvoices = invoiceRepository.count();
        long paidInvoices = invoiceRepository.countByPaymentStatus("PAID");
        long pendingInvoices = invoiceRepository.countByPaymentStatus("PENDING") + invoiceRepository.countByPaymentStatus("UNPAID");
        long overdueInvoices = invoiceRepository.countByPaymentStatus("OVERDUE") + invoiceRepository.countByStatus(InvoiceStatus.OVERDUE);
        long voidedInvoices = invoiceRepository.countByStatus(InvoiceStatus.VOID);
        long failedGeneration = invoiceRepository.countByDocumentStatus(InvoiceDocumentStatus.FAILED);

        BigDecimal totalInvoiced = Optional.ofNullable(invoiceRepository.calculateTotalInvoicedAmount()).orElse(BigDecimal.ZERO);
        BigDecimal outstanding = Optional.ofNullable(invoiceRepository.calculateOutstandingAmount()).orElse(BigDecimal.ZERO);
        BigDecimal totalCollected = totalInvoiced.subtract(outstanding);
        if (totalCollected.compareTo(BigDecimal.ZERO) < 0) totalCollected = BigDecimal.ZERO;

        BigDecimal totalRefunded = BigDecimal.ZERO;

        return InvoiceMetricsDto.builder()
                .totalInvoices(totalInvoices)
                .paidInvoices(paidInvoices)
                .pendingInvoices(pendingInvoices)
                .overdueInvoices(overdueInvoices)
                .voidedInvoices(voidedInvoices)
                .failedGenerationInvoices(failedGeneration)
                .totalInvoicedAmount(totalInvoiced)
                .totalCollectedAmount(totalCollected)
                .outstandingAmount(outstanding)
                .totalRefundedAmount(totalRefunded)
                .formattedTotalInvoiced(formatCurrency("INR", totalInvoiced))
                .formattedTotalCollected(formatCurrency("INR", totalCollected))
                .formattedOutstanding(formatCurrency("INR", outstanding))
                .formattedTotalRefunded(formatCurrency("INR", totalRefunded))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<InvoiceResponseDto> getFilteredInvoices(String statusStr, String paymentStatusStr, String search) {
        InvoiceStatus status = (statusStr != null && !statusStr.isBlank() && !"ALL".equalsIgnoreCase(statusStr)) ?
                InvoiceStatus.valueOf(statusStr.toUpperCase()) : null;
        String pStatus = (paymentStatusStr != null && !paymentStatusStr.isBlank() && !"ALL".equalsIgnoreCase(paymentStatusStr)) ?
                paymentStatusStr.trim() : null;
        String searchTerm = (search != null && !search.isBlank()) ? "%" + search.trim().toLowerCase() + "%" : null;

        List<InvoiceEntity> list = invoiceRepository.filterInvoices(status, pStatus, searchTerm);
        return list.stream().map(inv -> toResponseDto(inv, false)).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<InvoiceResponseDto> getCustomerInvoices(Long billingAccountId, Long companyId, Long userId) {
        List<InvoiceEntity> list;
        if (billingAccountId != null) {
            list = invoiceRepository.findByBillingAccountIdOrderByCreatedAtDesc(billingAccountId);
        } else if (companyId != null) {
            list = invoiceRepository.findByCompanyIdOrderByCreatedAtDesc(companyId);
        } else if (userId != null) {
            list = invoiceRepository.findByUserIdOrderByCreatedAtDesc(userId);
        } else {
            list = new ArrayList<>();
        }

        return list.stream().map(inv -> toResponseDto(inv, false)).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public InvoiceResponseDto getInvoiceDetail(Long invoiceId) {
        InvoiceEntity invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new IllegalArgumentException("Invoice not found: " + invoiceId));
        return toResponseDto(invoice, true);
    }

    @Override
    @Transactional(readOnly = true)
    public InvoiceResponseDto getInvoiceDetailByNumber(String invoiceNumber) {
        InvoiceEntity invoice = invoiceRepository.findByInvoiceNumber(invoiceNumber)
                .orElseThrow(() -> new IllegalArgumentException("Invoice not found: " + invoiceNumber));
        return toResponseDto(invoice, true);
    }

    @Override
    public InvoiceResponseDto toResponseDto(InvoiceEntity inv, boolean includeLines) {
        String curr = inv.getCurrency() != null ? inv.getCurrency() : "INR";

        List<InvoiceLineSnapshotDto> lines = null;
        if (includeLines) {
            List<InvoiceLineEntity> lineEntities = invoiceLineRepository.findByInvoiceIdOrderByLineNumberAsc(inv.getId());
            lines = lineEntities.stream()
                    .<InvoiceLineSnapshotDto>map(this::toLineSnapshotDto)
                    .collect(Collectors.toList());
        }

        InvoiceFinancialSnapshotDto snapshot = null;
        if (inv.getSnapshotJson() != null && !inv.getSnapshotJson().isBlank()) {
            snapshot = snapshotService.deserializeSnapshot(inv.getSnapshotJson());
        }

        return InvoiceResponseDto.builder()
                .id(inv.getId())
                .invoiceNumber(inv.getInvoiceNumber())
                .billingAccountId(inv.getBillingAccountId())
                .companyId(inv.getCompanyId())
                .userId(inv.getUserId())
                .transactionId(inv.getTransactionId())
                .subscriptionId(inv.getSubscriptionId())
                .billingEventType(inv.getBillingEventType())
                .businessEventId(inv.getBusinessEventId())
                .idempotencyKey(inv.getIdempotencyKey())
                .status(inv.getStatus())
                .paymentStatus(inv.getPaymentStatus())
                .invoiceDate(inv.getInvoiceDate())
                .dueDate(inv.getDueDate())
                .periodStart(inv.getPeriodStart())
                .periodEnd(inv.getPeriodEnd())
                .paymentTerms(inv.getPaymentTerms())
                .currency(curr)
                .subtotal(inv.getSubtotal())
                .discountAmount(inv.getDiscountAmount())
                .taxableSubtotal(inv.getTaxableSubtotal())
                .taxRate(inv.getTaxRate())
                .taxLabel(inv.getTaxLabel())
                .taxAmount(inv.getTaxAmount())
                .additionalCharges(inv.getAdditionalCharges())
                .creditsApplied(inv.getCreditsApplied())
                .totalAmount(inv.getTotalAmount())
                .amountPaid(inv.getAmountPaid())
                .amountRefunded(inv.getAmountRefunded())
                .amountDue(inv.getAmountDue())
                .formattedTotal(formatCurrency(curr, inv.getTotalAmount()))
                .formattedPaid(formatCurrency(curr, inv.getAmountPaid()))
                .formattedDue(formatCurrency(curr, inv.getAmountDue()))
                .formattedRefunded(formatCurrency(curr, inv.getAmountRefunded()))
                .customerName(inv.getCustomerName())
                .customerEmail(inv.getCustomerEmail())
                .billingAddress(inv.getBillingAddress())
                .customerTaxId(inv.getCustomerTaxId())
                .customerTaxStatus(inv.getCustomerTaxStatus())
                .sellerLegalName(inv.getSellerLegalName())
                .sellerTaxId(inv.getSellerTaxId())
                .sellerAddress(inv.getSellerAddress())
                .documentStatus(inv.getDocumentStatus())
                .documentHash(inv.getDocumentHash())
                .documentGeneratedAt(inv.getDocumentGeneratedAt())
                .documentGenerationError(inv.getDocumentGenerationError())
                .pdfUrl("/api/v1/billing/customer/invoices/" + inv.getId() + "/download")
                .voidReason(inv.getVoidReason())
                .voidedAt(inv.getVoidedAt())
                .voidedBy(inv.getVoidedBy())
                .correctionType(inv.getCorrectionType())
                .correctedInvoiceId(inv.getCorrectedInvoiceId())
                .lines(lines)
                .snapshot(snapshot)
                .createdAt(inv.getCreatedAt())
                .updatedAt(inv.getUpdatedAt())
                .build();
    }

    private InvoiceLineSnapshotDto toLineSnapshotDto(InvoiceLineEntity l) {
        return InvoiceLineSnapshotDto.builder()
                .lineNumber(l.getLineNumber())
                .lineType(l.getLineType())
                .productCode(l.getProductCode())
                .productName(l.getProductName())
                .planVersionId(l.getPlanVersionId())
                .description(l.getDescription())
                .quantity(l.getQuantity())
                .unitPrice(l.getUnitPrice())
                .currency(l.getCurrency())
                .grossAmount(l.getGrossAmount())
                .discountAmount(l.getDiscountAmount())
                .taxableAmount(l.getTaxableAmount())
                .taxRate(l.getTaxRate())
                .taxAmount(l.getTaxAmount())
                .netTotal(l.getNetTotal())
                .periodStart(l.getPeriodStart())
                .periodEnd(l.getPeriodEnd())
                .discountDescription(l.getDiscountDescription())
                .taxDescription(l.getTaxDescription())
                .metadataJson(l.getMetadataJson())
                .build();
    }

    private String formatCurrency(String currency, BigDecimal amount) {
        if (amount == null) amount = BigDecimal.ZERO;
        String symbol = "INR".equalsIgnoreCase(currency) ? "₹" : "$";
        return symbol + String.format("%,.2f", amount);
    }

    private void logAudit(String actorEmail, String action, String targetEntity, String targetId, String summary, String reason) {
        try {
            BillingAuditLogEntity audit = BillingAuditLogEntity.builder()
                    .actorEmail(actorEmail != null ? actorEmail : "system@hyrrapp.com")
                    .actorRole("SYSTEM")
                    .action(action)
                    .targetEntity(targetEntity)
                    .targetEntityId(targetId)
                    .safeSummary(summary)
                    .reason(reason)
                    .build();
            auditLogRepository.save(audit);
        } catch (Exception e) {
            log.warn("Failed to persist billing audit log: {}", e.getMessage());
        }
    }
}
