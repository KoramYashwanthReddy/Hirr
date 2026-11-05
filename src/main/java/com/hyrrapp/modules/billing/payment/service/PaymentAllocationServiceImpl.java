package com.hyrrapp.modules.billing.payment.service;

import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.ledger.service.FinancialLedgerPostingService;
import com.hyrrapp.modules.billing.repository.BillingAuditLogRepository;
import com.hyrrapp.modules.billing.repository.InvoiceRepository;
import com.hyrrapp.modules.billing.repository.PaymentAllocationRepository;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentAllocationServiceImpl implements PaymentAllocationService {

    private final PaymentAllocationRepository allocationRepository;
    private final PaymentTransactionRepository transactionRepository;
    private final InvoiceRepository invoiceRepository;
    private final BillingAuditLogRepository auditLogRepository;

    @Autowired(required = false)
    private FinancialLedgerPostingService financialLedgerPostingService;

    private static final DateTimeFormatter PERIOD_FORMATTER = DateTimeFormatter.ofPattern("yyyyMM");

    @Override
    @Transactional
    public PaymentAllocationEntity allocatePayment(Long transactionId, Long invoiceId, BigDecimal amount, String idempotencyKey, String actor) {
        Objects.requireNonNull(transactionId, "transactionId must not be null");
        Objects.requireNonNull(invoiceId, "invoiceId must not be null");
        Objects.requireNonNull(amount, "amount must not be null");

        BigDecimal sanitizedAmount = amount.setScale(2, RoundingMode.HALF_UP);
        if (sanitizedAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Allocation amount must be strictly positive: " + amount);
        }

        String effectiveActor = (actor != null && !actor.isBlank()) ? actor.trim() : "SYSTEM";

        // 1. Idempotency Check
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            Optional<PaymentAllocationEntity> existing = allocationRepository.findByIdempotencyKey(idempotencyKey.trim());
            if (existing.isPresent()) {
                log.info("Idempotent replay detected: Allocation {} already exists for key {}",
                        existing.get().getAllocationReference(), idempotencyKey);
                return existing.get();
            }
        }

        // 2. Fetch and Validate Payment Transaction
        PaymentTransactionEntity tx = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new IllegalArgumentException("Payment transaction not found: " + transactionId));

        if (tx.getStatus() != TransactionStatus.SUCCEEDED && tx.getStatus() != TransactionStatus.PARTIALLY_REFUNDED) {
            throw new IllegalStateException("Cannot allocate payment with status " + tx.getStatus() +
                    ". Only SUCCEEDED payments can be allocated to invoices.");
        }

        // 3. Fetch and Validate Invoice
        InvoiceEntity invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new IllegalArgumentException("Invoice not found: " + invoiceId));

        if (invoice.getStatus() == InvoiceStatus.VOID) {
            throw new IllegalStateException("Cannot allocate payment to voided invoice " + invoice.getInvoiceNumber());
        }

        // 4. Validate Currency Match
        String txCurr = (tx.getCurrency() != null) ? tx.getCurrency().trim().toUpperCase() : "INR";
        String invCurr = (invoice.getCurrency() != null) ? invoice.getCurrency().trim().toUpperCase() : "INR";
        if (!txCurr.equalsIgnoreCase(invCurr)) {
            throw new IllegalArgumentException("Currency mismatch between payment (" + txCurr + ") and invoice (" + invCurr + ")");
        }

        // 5. Enforce Non-Over-Allocation on Payment
        BigDecimal alreadyAllocatedFromTx = allocationRepository.sumAllocatedAmountByTransactionId(transactionId);
        BigDecimal maxAllocatableFromTx = tx.getAmount().subtract(alreadyAllocatedFromTx).setScale(2, RoundingMode.HALF_UP);
        if (sanitizedAmount.compareTo(maxAllocatableFromTx) > 0) {
            throw new IllegalArgumentException("Allocation amount (" + sanitizedAmount + " " + txCurr +
                    ") exceeds remaining unallocated payment balance (" + maxAllocatableFromTx + " " + txCurr + ")");
        }

        // 6. Enforce Non-Over-Allocation on Invoice
        BigDecimal currentDue = (invoice.getAmountDue() != null) ? invoice.getAmountDue() : invoice.getTotalAmount();
        if (sanitizedAmount.compareTo(currentDue) > 0) {
            throw new IllegalArgumentException("Allocation amount (" + sanitizedAmount + " " + txCurr +
                    ") exceeds invoice outstanding due (" + currentDue + " " + invCurr + ")");
        }

        // 7. Persist Allocation Record
        String allocRef = "ALC-" + LocalDateTime.now().format(PERIOD_FORMATTER) + "-" +
                UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        PaymentAllocationEntity allocation = PaymentAllocationEntity.builder()
                .allocationReference(allocRef)
                .transactionId(tx.getId())
                .invoiceId(invoice.getId())
                .billingAccountId(invoice.getBillingAccountId() != null ? invoice.getBillingAccountId() : tx.getBillingAccountId())
                .allocatedAmount(sanitizedAmount)
                .currency(txCurr)
                .idempotencyKey(idempotencyKey != null ? idempotencyKey.trim() : null)
                .allocatedAt(LocalDateTime.now())
                .allocatedBy(effectiveActor)
                .build();

        PaymentAllocationEntity savedAllocation = allocationRepository.save(allocation);
        if (savedAllocation == null) savedAllocation = allocation;

        // 8. Update Invoice Settlement Balances
        BigDecimal currentPaid = (invoice.getAmountPaid() != null) ? invoice.getAmountPaid() : BigDecimal.ZERO;
        BigDecimal newAmountPaid = currentPaid.add(sanitizedAmount).setScale(2, RoundingMode.HALF_UP);
        invoice.setAmountPaid(newAmountPaid);
        invoice.setTransactionId(tx.getId());

        BigDecimal refunded = (invoice.getAmountRefunded() != null) ? invoice.getAmountRefunded() : BigDecimal.ZERO;
        BigDecimal remainingDue = invoice.getTotalAmount().subtract(newAmountPaid).add(refunded).max(BigDecimal.ZERO);
        invoice.setAmountDue(remainingDue);

        if (remainingDue.compareTo(BigDecimal.ZERO) == 0) {
            invoice.setStatus(InvoiceStatus.PAID);
            invoice.setPaymentStatus("PAID");
        } else {
            invoice.setStatus(InvoiceStatus.PARTIALLY_PAID);
            invoice.setPaymentStatus("PARTIALLY_PAID");
        }
        invoiceRepository.save(invoice);

        // 9. Post Financial Ledger Entries
        if (financialLedgerPostingService != null && invoice.getBillingAccountId() != null) {
            try {
                financialLedgerPostingService.recordPaymentReceived(tx, "PAY-" + savedAllocation.getAllocationReference(), effectiveActor);
                financialLedgerPostingService.recordInvoiceSettled(invoice, "INV-" + savedAllocation.getAllocationReference(), effectiveActor);
            } catch (Exception ex) {
                log.warn("Non-blocking error posting financial ledger entry for allocation {}: {}",
                        savedAllocation.getAllocationReference(), ex.getMessage());
            }
        }

        // 10. Audit Trail
        try {
            auditLogRepository.save(BillingAuditLogEntity.builder()
                    .actorEmail(effectiveActor)
                    .action("PAYMENT_ALLOCATED")
                    .targetEntity("PaymentAllocationEntity")
                    .targetEntityId(savedAllocation.getId() != null ? savedAllocation.getId().toString() : "0")
                    .safeSummary("Allocated " + sanitizedAmount + " " + txCurr + " from TXN " + tx.getTransactionNo() +
                            " to Invoice " + invoice.getInvoiceNumber() + ". Ref: " + allocRef)
                    .outcome("SUCCESS")
                    .build());
        } catch (Exception ex) {
            log.warn("Failed to write audit log for payment allocation: {}", ex.getMessage());
        }

        log.info("Successfully allocated payment {} to invoice {} for amount {} {}",
                tx.getTransactionNo(), invoice.getInvoiceNumber(), sanitizedAmount, txCurr);

        return savedAllocation;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaymentAllocationEntity> getAllocationsByTransactionId(Long transactionId) {
        return allocationRepository.findByTransactionIdOrderByAllocatedAtDesc(transactionId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaymentAllocationEntity> getAllocationsByInvoiceId(Long invoiceId) {
        return allocationRepository.findByInvoiceIdOrderByAllocatedAtDesc(invoiceId);
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal getRemainingUnallocatedAmount(Long transactionId) {
        PaymentTransactionEntity tx = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new IllegalArgumentException("Transaction not found: " + transactionId));
        BigDecimal allocated = allocationRepository.sumAllocatedAmountByTransactionId(transactionId);
        return tx.getAmount().subtract(allocated).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal getRemainingUnsettledAmount(Long invoiceId) {
        InvoiceEntity invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new IllegalArgumentException("Invoice not found: " + invoiceId));
        BigDecimal allocated = allocationRepository.sumAllocatedAmountByInvoiceId(invoiceId);
        return invoice.getTotalAmount().subtract(allocated).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }
}

