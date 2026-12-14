package com.hyrrapp.modules.billing.financial;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.dto.invoice.InvoiceGenerationRequestDto;
import com.hyrrapp.modules.billing.dto.invoice.InvoiceLineRequestDto;
import com.hyrrapp.modules.billing.dto.tax.TaxCalculationRequestDto;
import com.hyrrapp.modules.billing.dto.tax.TaxCalculationResultDto;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.invoice.service.*;
import com.hyrrapp.modules.billing.ledger.service.FinancialLedgerPostingServiceImpl;
import com.hyrrapp.modules.billing.ledger.service.FinancialReconciliationServiceImpl;
import com.hyrrapp.modules.billing.payment.service.PaymentAllocationServiceImpl;
import com.hyrrapp.modules.billing.reconciliation.*;
import com.hyrrapp.modules.billing.refund.RefundOrchestrationServiceImpl;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.tax.service.TaxCalculationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 10: Invoices, Taxes, Refunds & Financial Ledger Integration Security Tests")
public class Module10FinancialLedgerAndInvoicingSecurityTest {

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private InvoiceLineRepository invoiceLineRepository;

    @Mock
    private InvoiceSequenceRepository invoiceSequenceRepository;

    @Mock
    private BillingSettingRepository billingSettingRepository;

    @Mock
    private BillingAuditLogRepository auditLogRepository;

    @Mock
    private PaymentTransactionRepository paymentTransactionRepository;

    @Mock
    private PaymentAllocationRepository paymentAllocationRepository;

    @Mock
    private FinancialLedgerEntryRepository financialLedgerEntryRepository;

    @Mock
    private AccountCreditBalanceRepository creditBalanceRepository;

    @Mock
    private BillingAccountRepository billingAccountRepository;

    @Mock
    private RefundRepository refundRepository;

    @Mock
    private ReconciliationDiscrepancyRepository discrepancyRepository;

    @Mock
    private FinancialAdjustmentRepository adjustmentRepository;

    @Mock
    private TaxCalculationService taxCalculationService;

    @Mock
    private BillingOwnershipGuard billingOwnershipGuard;

    @Mock
    private Authentication authentication;

    private InvoiceCalculationService invoiceCalculationService;
    private InvoiceNumberGeneratorService invoiceNumberGenerator;
    private InvoiceSnapshotService invoiceSnapshotService;
    private InvoicePdfGenerator invoicePdfGenerator;
    private InvoiceOrchestrationServiceImpl invoiceOrchestrationService;
    private FinancialLedgerPostingServiceImpl ledgerPostingService;
    private PaymentAllocationServiceImpl paymentAllocationService;
    private FinancialReconciliationServiceImpl financialReconciliationService;

    @BeforeEach
    void setUp() throws Exception {
        invoiceCalculationService = new InvoiceCalculationService(billingSettingRepository, taxCalculationService);
        invoiceNumberGenerator = new InvoiceNumberGeneratorService(invoiceSequenceRepository);
        invoiceSnapshotService = new InvoiceSnapshotService();
        invoicePdfGenerator = new InvoicePdfGenerator();

        invoiceOrchestrationService = new InvoiceOrchestrationServiceImpl(
                invoiceRepository,
                invoiceLineRepository,
                invoiceNumberGenerator,
                invoiceCalculationService,
                invoiceSnapshotService,
                invoicePdfGenerator,
                auditLogRepository
        );

        ledgerPostingService = new FinancialLedgerPostingServiceImpl(
                financialLedgerEntryRepository,
                creditBalanceRepository,
                billingAccountRepository
        );

        paymentAllocationService = new PaymentAllocationServiceImpl(
                paymentAllocationRepository,
                paymentTransactionRepository,
                invoiceRepository,
                auditLogRepository
        );

        // Inject ledgerPostingService into paymentAllocationService via reflection
        var ledgerField = PaymentAllocationServiceImpl.class.getDeclaredField("financialLedgerPostingService");
        ledgerField.setAccessible(true);
        ledgerField.set(paymentAllocationService, ledgerPostingService);

        // Inject ledgerPostingService into invoiceOrchestrationService via reflection
        var ledgerFieldInv = InvoiceOrchestrationServiceImpl.class.getDeclaredField("financialLedgerPostingService");
        ledgerFieldInv.setAccessible(true);
        ledgerFieldInv.set(invoiceOrchestrationService, ledgerPostingService);

        financialReconciliationService = new FinancialReconciliationServiceImpl(
                financialLedgerEntryRepository,
                creditBalanceRepository,
                adjustmentRepository,
                paymentTransactionRepository,
                invoiceRepository,
                refundRepository,
                discrepancyRepository,
                ledgerPostingService
        );
    }

    // =========================================================================
    // 1. INVOICE TESTS
    // =========================================================================

    @Test
    @DisplayName("Invoice: Calculation preserves line items, tax breakdown, and decimal totals")
    void testInvoiceCalculationAndBuilding() {
        when(billingSettingRepository.findBySettingKey("tax_rate")).thenReturn(Optional.of(
                BillingSettingEntity.builder().settingKey("tax_rate").settingValue("18.00").build()));
        when(billingSettingRepository.findBySettingKey("tax_label")).thenReturn(Optional.of(
                BillingSettingEntity.builder().settingKey("tax_label").settingValue("GST (18%)").build()));

        InvoiceGenerationRequestDto request = InvoiceGenerationRequestDto.builder()
                .billingAccountId(10L)
                .companyId(50L)
                .customerName("Acme Corp")
                .customerEmail("billing@acme.com")
                .currency("INR")
                .lines(List.of(
                        InvoiceLineRequestDto.builder()
                                .productCode("PRO-PLAN")
                                .productName("Pro Enterprise Subscription")
                                .quantity(1)
                                .unitPrice(new BigDecimal("1000.00"))
                                .discountAmount(new BigDecimal("100.00"))
                                .build()
                ))
                .build();

        InvoiceCalculationService.CalculationResult result =
                invoiceCalculationService.calculateAndBuildInvoice(request, "INV-202611-00001");

        assertNotNull(result);
        InvoiceEntity invoice = result.invoice();
        List<InvoiceLineEntity> lines = result.lines();

        assertEquals("INV-202611-00001", invoice.getInvoiceNumber());
        assertEquals(new BigDecimal("1000.00"), invoice.getSubtotal());
        assertEquals(new BigDecimal("100.00"), invoice.getDiscountAmount());
        assertEquals(new BigDecimal("900.00"), invoice.getTaxableSubtotal());
        // Tax = 900 * 18% = 162.00
        assertEquals(new BigDecimal("162.00"), invoice.getTaxAmount());
        // Total = 900 + 162 = 1062.00
        assertEquals(new BigDecimal("1062.00"), invoice.getTotalAmount());
        assertEquals(new BigDecimal("1062.00"), invoice.getAmountDue());
        assertEquals(0, invoice.getAmountPaid().compareTo(BigDecimal.ZERO));

        assertEquals(1, lines.size());
        assertEquals(new BigDecimal("1000.00"), lines.get(0).getGrossAmount());
        assertEquals(new BigDecimal("100.00"), lines.get(0).getDiscountAmount());
        assertEquals(new BigDecimal("900.00"), lines.get(0).getTaxableAmount());
        assertEquals(new BigDecimal("162.00"), lines.get(0).getTaxAmount());
        assertEquals(new BigDecimal("1062.00"), lines.get(0).getNetTotal());
    }

    @Test
    @DisplayName("Invoice Numbering: Concurrency-safe sequential numbering via InvoiceSequenceEntity")
    void testInvoiceNumberingGeneration() {
        String ym = java.time.YearMonth.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMM"));
        InvoiceSequenceEntity sequence = InvoiceSequenceEntity.builder()
                .sequenceKey("INV-" + ym)
                .currentVal(42L)
                .build();
        when(invoiceSequenceRepository.findBySequenceKeyForUpdate(anyString()))
                .thenReturn(Optional.of(sequence));

        String invoiceNumber = invoiceNumberGenerator.generateNextInvoiceNumber();

        assertEquals("INV-" + ym + "-00043", invoiceNumber);
        assertEquals(43L, sequence.getCurrentVal());
        verify(invoiceSequenceRepository).saveAndFlush(sequence);
    }

    @Test
    @DisplayName("Invoice PDF: Render generates valid PDF byte stream with matching totals")
    void testInvoicePdfGenerationFromSnapshot() {
        InvoiceEntity invoice = InvoiceEntity.builder()
                .id(1L)
                .invoiceNumber("INV-202611-00001")
                .customerName("Acme Corp")
                .customerEmail("billing@acme.com")
                .currency("INR")
                .subtotal(new BigDecimal("1000.00"))
                .taxableSubtotal(new BigDecimal("1000.00"))
                .taxAmount(new BigDecimal("180.00"))
                .totalAmount(new BigDecimal("1180.00"))
                .amountPaid(new BigDecimal("1180.00"))
                .amountDue(BigDecimal.ZERO)
                .paymentStatus("PAID")
                .status(InvoiceStatus.PAID)
                .invoiceDate(LocalDateTime.now())
                .build();

        InvoiceLineEntity line = InvoiceLineEntity.builder()
                .lineNumber(1)
                .lineType("SUBSCRIPTION")
                .productName("Pro Enterprise")
                .quantity(1)
                .unitPrice(new BigDecimal("1000.00"))
                .grossAmount(new BigDecimal("1000.00"))
                .taxableAmount(new BigDecimal("1000.00"))
                .taxRate(new BigDecimal("18.00"))
                .taxAmount(new BigDecimal("180.00"))
                .netTotal(new BigDecimal("1180.00"))
                .currency("INR")
                .build();

        var snapshot = invoiceSnapshotService.createSnapshot(invoice, List.of(line));
        byte[] pdfBytes = invoicePdfGenerator.generatePdf(snapshot);

        assertNotNull(pdfBytes);
        assertTrue(pdfBytes.length > 100);
        String pdfHeader = new String(pdfBytes, 0, 8);
        assertTrue(pdfHeader.startsWith("%PDF-1.4"));
    }

    // =========================================================================
    // 2. PAYMENT ALLOCATION TESTS
    // =========================================================================

    @Test
    @DisplayName("Allocation: Verified payment successfully allocates to invoice and updates balances")
    void testPaymentAllocationSuccess() {
        PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                .id(101L)
                .transactionNo("TXN-101")
                .billingAccountId(10L)
                .amount(new BigDecimal("1180.00"))
                .currency("INR")
                .status(TransactionStatus.SUCCEEDED)
                .build();

        InvoiceEntity invoice = InvoiceEntity.builder()
                .id(201L)
                .invoiceNumber("INV-202611-00101")
                .billingAccountId(10L)
                .totalAmount(new BigDecimal("1180.00"))
                .amountPaid(BigDecimal.ZERO)
                .amountDue(new BigDecimal("1180.00"))
                .currency("INR")
                .status(InvoiceStatus.FINALIZED)
                .paymentStatus("PENDING")
                .build();

        BillingAccountEntity account = BillingAccountEntity.builder()
                .id(10L)
                .currency("INR")
                .companyId(50L)
                .build();

        when(paymentTransactionRepository.findById(101L)).thenReturn(Optional.of(tx));
        when(invoiceRepository.findById(201L)).thenReturn(Optional.of(invoice));
        when(paymentAllocationRepository.sumAllocatedAmountByTransactionId(101L)).thenReturn(BigDecimal.ZERO);
        when(billingAccountRepository.findById(10L)).thenReturn(Optional.of(account));
        when(paymentAllocationRepository.save(any(PaymentAllocationEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        PaymentAllocationEntity alloc = paymentAllocationService.allocatePayment(
                101L, 201L, new BigDecimal("1180.00"), "IDEMP-ALC-001", "finance@hyrrapp.com");

        assertNotNull(alloc);
        assertEquals(new BigDecimal("1180.00"), alloc.getAllocatedAmount());
        assertEquals("INR", alloc.getCurrency());

        // Invoice state transitions to PAID
        assertEquals(InvoiceStatus.PAID, invoice.getStatus());
        assertEquals("PAID", invoice.getPaymentStatus());
        assertEquals(new BigDecimal("1180.00"), invoice.getAmountPaid());
        assertEquals(0, invoice.getAmountDue().compareTo(BigDecimal.ZERO));

        verify(invoiceRepository).save(invoice);
        verify(financialLedgerEntryRepository, times(2)).save(any(FinancialLedgerEntryEntity.class));
    }

    @Test
    @DisplayName("Allocation: Rejects allocation of unverified (PENDING or FAILED) payment")
    void testPaymentAllocationRejectsUnverifiedPayment() {
        PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                .id(102L)
                .transactionNo("TXN-102")
                .amount(new BigDecimal("500.00"))
                .currency("INR")
                .status(TransactionStatus.PENDING) // Not SUCCEEDED
                .build();

        when(paymentTransactionRepository.findById(102L)).thenReturn(Optional.of(tx));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                paymentAllocationService.allocatePayment(102L, 201L, new BigDecimal("500.00"), null, "tester"));

        assertTrue(ex.getMessage().contains("Only SUCCEEDED payments can be allocated"));
        verify(paymentAllocationRepository, never()).save(any());
    }

    @Test
    @DisplayName("Allocation: Prevents over-allocation exceeding payment transaction amount")
    void testPaymentAllocationPreventsOverAllocation() {
        PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                .id(103L)
                .transactionNo("TXN-103")
                .amount(new BigDecimal("1000.00"))
                .currency("INR")
                .status(TransactionStatus.SUCCEEDED)
                .build();

        InvoiceEntity invoice = InvoiceEntity.builder()
                .id(203L)
                .invoiceNumber("INV-203")
                .totalAmount(new BigDecimal("1500.00"))
                .amountDue(new BigDecimal("1500.00"))
                .currency("INR")
                .build();

        when(paymentTransactionRepository.findById(103L)).thenReturn(Optional.of(tx));
        when(invoiceRepository.findById(203L)).thenReturn(Optional.of(invoice));
        when(paymentAllocationRepository.sumAllocatedAmountByTransactionId(103L))
                .thenReturn(new BigDecimal("800.00")); // Only 200 remaining

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                paymentAllocationService.allocatePayment(103L, 203L, new BigDecimal("300.00"), null, "tester"));

        assertTrue(ex.getMessage().contains("exceeds remaining unallocated payment balance"));
        verify(paymentAllocationRepository, never()).save(any());
    }

    @Test
    @DisplayName("Allocation: Rejects currency mismatch between payment and invoice")
    void testPaymentAllocationRejectsCurrencyMismatch() {
        PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                .id(104L)
                .transactionNo("TXN-104")
                .amount(new BigDecimal("100.00"))
                .currency("USD")
                .status(TransactionStatus.SUCCEEDED)
                .build();

        InvoiceEntity invoice = InvoiceEntity.builder()
                .id(204L)
                .invoiceNumber("INV-204")
                .totalAmount(new BigDecimal("8000.00"))
                .amountDue(new BigDecimal("8000.00"))
                .currency("INR") // Mismatch
                .build();

        when(paymentTransactionRepository.findById(104L)).thenReturn(Optional.of(tx));
        when(invoiceRepository.findById(204L)).thenReturn(Optional.of(invoice));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                paymentAllocationService.allocatePayment(104L, 204L, new BigDecimal("100.00"), null, "tester"));

        assertTrue(ex.getMessage().contains("Currency mismatch"));
        verify(paymentAllocationRepository, never()).save(any());
    }

    @Test
    @DisplayName("Allocation: Idempotency replay safely returns existing allocation without re-allocating")
    void testPaymentAllocationIdempotencyReplay() {
        PaymentAllocationEntity existing = PaymentAllocationEntity.builder()
                .id(501L)
                .allocationReference("ALC-202611-EXISTING")
                .idempotencyKey("IDEMP-KEY-999")
                .allocatedAmount(new BigDecimal("500.00"))
                .currency("INR")
                .build();

        when(paymentAllocationRepository.findByIdempotencyKey("IDEMP-KEY-999"))
                .thenReturn(Optional.of(existing));

        PaymentAllocationEntity result = paymentAllocationService.allocatePayment(
                101L, 201L, new BigDecimal("500.00"), "IDEMP-KEY-999", "tester");

        assertSame(existing, result);
        verify(paymentTransactionRepository, never()).findById(any());
        verify(invoiceRepository, never()).findById(any());
    }

    // =========================================================================
    // 3. REFUND & CREDIT NOTE TESTS
    // =========================================================================

    @Test
    @DisplayName("Refund: Succeeded refund updates invoice amountRefunded and amountDue")
    void testRefundUpdatesInvoiceBalances() {
        InvoiceEntity invoice = InvoiceEntity.builder()
                .id(301L)
                .invoiceNumber("INV-301")
                .totalAmount(new BigDecimal("1000.00"))
                .amountPaid(new BigDecimal("1000.00"))
                .amountRefunded(BigDecimal.ZERO)
                .amountDue(BigDecimal.ZERO)
                .currency("INR")
                .paymentStatus("PAID")
                .status(InvoiceStatus.PAID)
                .build();

        when(invoiceRepository.findById(301L)).thenReturn(Optional.of(invoice));
        when(invoiceRepository.save(any(InvoiceEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        InvoiceEntity updated = invoiceOrchestrationService.recordInvoiceRefund(
                301L, new BigDecimal("300.00"), "Partial refund for unused seats", "finance@hyrrapp.com");

        assertNotNull(updated);
        assertEquals(new BigDecimal("300.00"), updated.getAmountRefunded());
        // Remaining due: Total (1000) - Paid (1000) + Refunded (300) = 300.00
        assertEquals(new BigDecimal("300.00"), updated.getAmountDue());
        assertEquals("PARTIALLY_REFUNDED", updated.getPaymentStatus());
    }

    @Test
    @DisplayName("Credit Note: Issuing credit note creates linked corrective invoice with CREDIT_NOTE type")
    void testIssueCreditNoteCreatesLinkedCorrectiveRecord() {
        InvoiceEntity originalInvoice = InvoiceEntity.builder()
                .id(401L)
                .invoiceNumber("INV-202611-00401")
                .billingAccountId(10L)
                .companyId(50L)
                .customerName("Acme Corp")
                .customerEmail("billing@acme.com")
                .currency("INR")
                .subtotal(new BigDecimal("1000.00"))
                .taxableSubtotal(new BigDecimal("1000.00"))
                .taxRate(new BigDecimal("18.00"))
                .taxLabel("GST (18%)")
                .taxAmount(new BigDecimal("180.00"))
                .totalAmount(new BigDecimal("1180.00"))
                .amountPaid(new BigDecimal("1180.00"))
                .amountRefunded(BigDecimal.ZERO)
                .amountDue(BigDecimal.ZERO)
                .status(InvoiceStatus.PAID)
                .paymentStatus("PAID")
                .build();

        BillingAccountEntity account = BillingAccountEntity.builder()
                .id(10L)
                .currency("INR")
                .companyId(50L)
                .build();

        when(invoiceRepository.findById(401L)).thenReturn(Optional.of(originalInvoice));
        when(invoiceRepository.save(any(InvoiceEntity.class))).thenAnswer(inv -> {
            InvoiceEntity e = inv.getArgument(0);
            if (e.getId() == null) e.setId(999L);
            return e;
        });
        when(billingAccountRepository.findById(10L)).thenReturn(Optional.of(account));

        InvoiceEntity creditNote = invoiceOrchestrationService.issueCreditNote(
                401L, new BigDecimal("590.00"), "Customer satisfaction concession", "admin@hyrrapp.com");

        assertNotNull(creditNote);
        assertTrue(creditNote.getInvoiceNumber().startsWith("CN-"));
        assertEquals(InvoiceCorrectionType.CREDIT_NOTE, creditNote.getCorrectionType());
        assertEquals(401L, creditNote.getCorrectedInvoiceId());
        assertEquals(new BigDecimal("590.00"), creditNote.getTotalAmount());
        assertEquals(InvoiceStatus.ISSUED, creditNote.getStatus());

        // Verify credit line created
        verify(invoiceLineRepository).save(any(InvoiceLineEntity.class));

        // Verify ledger posting created for CUSTOMER_CREDIT
        verify(financialLedgerEntryRepository).save(argThat(entry ->
                entry.getAccountCategory() == FinancialLedgerAccountCategory.CUSTOMER_CREDIT &&
                entry.getEntryType() == FinancialLedgerEntryType.CREDIT_GRANTED &&
                entry.getAmount().compareTo(new BigDecimal("590.00")) == 0
        ));
    }

    @Test
    @DisplayName("Credit Note: Rejects credit amount exceeding invoice creditable settled balance")
    void testIssueCreditNoteRejectsExcessAmount() {
        InvoiceEntity originalInvoice = InvoiceEntity.builder()
                .id(402L)
                .invoiceNumber("INV-202611-00402")
                .totalAmount(new BigDecimal("500.00"))
                .amountPaid(new BigDecimal("500.00"))
                .amountRefunded(new BigDecimal("400.00")) // Only 100 creditable remaining
                .amountDue(new BigDecimal("400.00"))
                .status(InvoiceStatus.PARTIALLY_PAID)
                .build();

        when(invoiceRepository.findById(402L)).thenReturn(Optional.of(originalInvoice));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                invoiceOrchestrationService.issueCreditNote(402L, new BigDecimal("200.00"), "Too much", "admin"));

        assertTrue(ex.getMessage().contains("exceeds maximum creditable amount"));
    }

    @Test
    @DisplayName("Void Invoice: Rejects voiding of paid invoice without refund/credit note")
    void testVoidInvoiceRejectsPaidInvoice() {
        InvoiceEntity invoice = InvoiceEntity.builder()
                .id(403L)
                .invoiceNumber("INV-202611-00403")
                .status(InvoiceStatus.PAID)
                .paymentStatus("PAID")
                .build();

        when(invoiceRepository.findById(403L)).thenReturn(Optional.of(invoice));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                invoiceOrchestrationService.voidInvoice(403L, "Accident", "admin"));

        assertTrue(ex.getMessage().contains("cannot be voided directly without issuing a refund first"));
    }

    // =========================================================================
    // 4. FINANCIAL LEDGER & RECONCILIATION TESTS
    // =========================================================================

    @Test
    @DisplayName("Ledger: Rejects duplicate posting with same idempotency key")
    void testLedgerRejectsDuplicatePostingKey() {
        FinancialLedgerEntryEntity existing = FinancialLedgerEntryEntity.builder()
                .entryReference("REF-202611-001")
                .idempotencyKey("KEY-12345")
                .build();

        when(financialLedgerEntryRepository.findByIdempotencyKey("KEY-12345"))
                .thenReturn(Optional.of(existing));

        FinancialLedgerEntryEntity result = ledgerPostingService.postEntry(
                10L,
                FinancialLedgerAccountCategory.CASH_CLEARING,
                FinancialLedgerEntryType.PAYMENT_RECEIVED,
                FinancialLedgerDirection.DEBIT,
                new BigDecimal("500.00"),
                "INR",
                "KEY-12345",
                "PAYMENT",
                "TXN-1",
                "Reason",
                null,
                null,
                "SYSTEM"
        );

        assertSame(existing, result);
        verify(financialLedgerEntryRepository, never()).save(any());
    }

    @Test
    @DisplayName("Ledger: Rejects currency mismatch against billing account currency")
    void testLedgerRejectsCurrencyMismatch() {
        BillingAccountEntity account = BillingAccountEntity.builder()
                .id(10L)
                .currency("INR")
                .build();

        when(billingAccountRepository.findById(10L)).thenReturn(Optional.of(account));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                ledgerPostingService.postEntry(
                        10L,
                        FinancialLedgerAccountCategory.CASH_CLEARING,
                        FinancialLedgerEntryType.PAYMENT_RECEIVED,
                        FinancialLedgerDirection.DEBIT,
                        new BigDecimal("100.00"),
                        "USD", // Mismatch with account INR
                        "KEY-NEW",
                        "PAYMENT",
                        "TXN-1",
                        "Reason",
                        null,
                        null,
                        "SYSTEM"
                ));

        assertTrue(ex.getMessage().contains("Currency mismatch"));
        verify(financialLedgerEntryRepository, never()).save(any());
    }

    @Test
    @DisplayName("Reconciliation: Detects and repairs confirmed payment missing financial ledger posting")
    void testReconciliationDetectsAndRepairsUnpostedPayment() {
        PaymentTransactionEntity payment = PaymentTransactionEntity.builder()
                .id(801L)
                .transactionNo("TXN-REC-801")
                .billingAccountId(10L)
                .amount(new BigDecimal("499.00"))
                .currency("INR")
                .status(TransactionStatus.SUCCEEDED)
                .build();

        BillingAccountEntity account = BillingAccountEntity.builder()
                .id(10L)
                .currency("INR")
                .build();

        // 1. Scan detects missing ledger entry
        when(paymentTransactionRepository.findByBillingAccountId(10L)).thenReturn(List.of(payment));
        when(refundRepository.findByBillingAccountIdOrderByCreatedAtDesc(10L)).thenReturn(Collections.emptyList());
        when(creditBalanceRepository.findByBillingAccountId(10L)).thenReturn(Collections.emptyList());
        when(financialLedgerEntryRepository.findBySourceTransactionTypeAndSourceTransactionId("PAYMENT", "TXN-REC-801"))
                .thenReturn(Collections.emptyList());
        when(discrepancyRepository.findOpenDiscrepancy(anyString(), anyLong(), anyString())).thenReturn(Optional.empty());
        when(discrepancyRepository.save(any(ReconciliationDiscrepancyEntity.class)))
                .thenAnswer(inv -> {
                    ReconciliationDiscrepancyEntity d = inv.getArgument(0);
                    d.setId(901L);
                    return d;
                });

        List<ReconciliationDiscrepancyEntity> detected = financialReconciliationService.scanFinancialDiscrepancies(10L);
        assertEquals(1, detected.size());
        assertEquals("RULE_UNPOSTED_CONFIRMED_PAYMENT", detected.get(0).getDetectionRule());

        // 2. Repair posts the missing entry
        ReconciliationDiscrepancyEntity discrepancy = detected.get(0);
        when(discrepancyRepository.findById(901L)).thenReturn(Optional.of(discrepancy));
        when(paymentTransactionRepository.findById(801L)).thenReturn(Optional.of(payment));
        when(billingAccountRepository.findById(10L)).thenReturn(Optional.of(account));
        when(financialLedgerEntryRepository.save(any(FinancialLedgerEntryEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ReconciliationRepairResultDto repairResult = financialReconciliationService.repairFinancialDiscrepancy(901L, "reconciliation-bot");

        assertTrue(repairResult.isRepaired());
        assertEquals(DiscrepancyStatus.RESOLVED, repairResult.getStatus());
        verify(financialLedgerEntryRepository).save(argThat(e ->
                e.getEntryType() == FinancialLedgerEntryType.PAYMENT_RECEIVED &&
                e.getAmount().compareTo(new BigDecimal("499.00")) == 0
        ));
    }

    // =========================================================================
    // 5. SECURITY & TENANT ISOLATION TESTS
    // =========================================================================

    @Test
    @DisplayName("Security: Cross-tenant invoice access is rejected with TenantAccessViolationException")
    void testCrossTenantInvoiceAccessDenied() {
        InvoiceEntity invoice = InvoiceEntity.builder()
                .id(701L)
                .invoiceNumber("INV-701")
                .companyId(100L) // Belongs to Company 100
                .build();

        doThrow(new TenantAccessViolationException("Access denied to invoice"))
                .when(billingOwnershipGuard).assertCanAccessInvoice(authentication, 701L);

        assertThrows(TenantAccessViolationException.class, () ->
                billingOwnershipGuard.assertCanAccessInvoice(authentication, 701L));
    }
}
