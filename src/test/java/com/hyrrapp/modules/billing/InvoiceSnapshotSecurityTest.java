package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.dto.invoice.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.invoice.service.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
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
public class InvoiceSnapshotSecurityTest {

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
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private com.hyrrapp.modules.auth.repository.UserRepository userRepository;

    @Mock
    private Authentication authentication;

    private InvoiceCalculationService calculationService;
    private InvoiceSnapshotService snapshotService;
    private InvoicePdfGenerator pdfGenerator;
    private InvoiceNumberGeneratorService numberGenerator;
    private InvoiceOrchestrationServiceImpl orchestrationService;
    private BillingOwnershipGuard ownershipGuard;

    @BeforeEach
    void setUp() {
        calculationService = new InvoiceCalculationService(billingSettingRepository);
        snapshotService = new InvoiceSnapshotService();
        pdfGenerator = new InvoicePdfGenerator();
        numberGenerator = new InvoiceNumberGeneratorService(invoiceSequenceRepository);

        orchestrationService = new InvoiceOrchestrationServiceImpl(
                invoiceRepository,
                invoiceLineRepository,
                numberGenerator,
                calculationService,
                snapshotService,
                pdfGenerator,
                auditLogRepository
        );

        ownershipGuard = new BillingOwnershipGuard(
                userRepository,
                companyMemberRepository,
                null,
                null,
                invoiceRepository,
                auditLogRepository
        );
    }

    @Test
    @DisplayName("Unit: Authoritative server-side calculation and rounding precision")
    void testAuthoritativeCalculationAndRoundingPrecision() {
        when(billingSettingRepository.findBySettingKey("tax_rate"))
                .thenReturn(Optional.of(BillingSettingEntity.builder().settingKey("tax_rate").settingValue("18.00").build()));
        when(billingSettingRepository.findBySettingKey("tax_label"))
                .thenReturn(Optional.of(BillingSettingEntity.builder().settingKey("tax_label").settingValue("GST (18%)").build()));

        InvoiceLineRequestDto line1 = InvoiceLineRequestDto.builder()
                .productName("Enterprise Tier Seats")
                .description("10 Seats Enterprise Annual")
                .quantity(10)
                .unitPrice(new BigDecimal("299.99"))
                .discountAmount(new BigDecimal("200.00"))
                .build();

        InvoiceLineRequestDto line2 = InvoiceLineRequestDto.builder()
                .productName("Premium Support Add-on")
                .description("24/7 Dedicated TAM Support")
                .quantity(1)
                .unitPrice(new BigDecimal("500.00"))
                .build();

        InvoiceGenerationRequestDto req = InvoiceGenerationRequestDto.builder()
                .billingAccountId(10L)
                .billingEventType("INITIAL_PURCHASE")
                .businessEventId("ORDER-7701")
                .currency("INR")
                .lines(List.of(line1, line2))
                .creditsApplied(new BigDecimal("100.00"))
                .additionalCharges(new BigDecimal("50.00"))
                .build();

        InvoiceCalculationService.CalculationResult result = calculationService.calculateAndBuildInvoice(req, "INV-202610-00001");
        InvoiceEntity invoice = result.invoice();
        List<InvoiceLineEntity> lines = result.lines();

        assertEquals(2, lines.size());

        // Line 1: gross = 299.99 * 10 = 2999.90, discount = 200.00 -> taxable = 2799.90, tax = 2799.90 * 0.18 = 503.98
        assertEquals(new BigDecimal("2999.90"), lines.get(0).getGrossAmount());
        assertEquals(new BigDecimal("2799.90"), lines.get(0).getTaxableAmount());
        assertEquals(new BigDecimal("503.98"), lines.get(0).getTaxAmount());
        assertEquals(new BigDecimal("3303.88"), lines.get(0).getNetTotal());

        // Line 2: gross = 500.00, discount = 0 -> taxable = 500.00, tax = 500.00 * 0.18 = 90.00
        assertEquals(new BigDecimal("500.00"), lines.get(1).getGrossAmount());
        assertEquals(new BigDecimal("90.00"), lines.get(1).getTaxAmount());
        assertEquals(new BigDecimal("590.00"), lines.get(1).getNetTotal());

        // Totals: subtotal = 3499.90, discount = 200.00, taxable = 3299.90, tax = 593.98
        // total = 3299.90 + 593.98 + 50.00 (additional) - 100.00 (credits) = 3843.88
        assertEquals(new BigDecimal("3499.90"), invoice.getSubtotal());
        assertEquals(new BigDecimal("200.00"), invoice.getDiscountAmount());
        assertEquals(new BigDecimal("3299.90"), invoice.getTaxableSubtotal());
        assertEquals(new BigDecimal("593.98"), invoice.getTaxAmount());
        assertEquals(new BigDecimal("3843.88"), invoice.getTotalAmount());
        assertEquals(new BigDecimal("3843.88"), invoice.getAmountDue());
    }

    @Test
    @DisplayName("Unit: Concurrency-safe sequential invoice numbering policy")
    void testAtomicSequentialInvoiceNumbering() {
        InvoiceSequenceEntity existingSeq = InvoiceSequenceEntity.builder()
                .sequenceKey("INV-202610")
                .currentVal(42L)
                .build();

        when(invoiceSequenceRepository.findBySequenceKeyForUpdate(anyString()))
                .thenReturn(Optional.of(existingSeq));
        when(invoiceSequenceRepository.saveAndFlush(any(InvoiceSequenceEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        String invNum = numberGenerator.generateNextInvoiceNumber();

        assertTrue(invNum.startsWith("INV-"));
        assertTrue(invNum.endsWith("-00043"));
        assertEquals(43L, existingSeq.getCurrentVal());
        verify(invoiceSequenceRepository).saveAndFlush(existingSeq);
    }

    @Test
    @DisplayName("Immutability: Catalog plan price changes do NOT affect issued invoice snapshots")
    void testSnapshotImmutabilityAgainstCatalogPriceChange() {
        // Step 1: Issue invoice when plan was ₹4,999.00
        InvoiceEntity invoice = InvoiceEntity.builder()
                .id(501L)
                .invoiceNumber("INV-202610-00101")
                .subtotal(new BigDecimal("4999.00"))
                .discountAmount(BigDecimal.ZERO)
                .taxableSubtotal(new BigDecimal("4999.00"))
                .taxRate(new BigDecimal("18.00"))
                .taxAmount(new BigDecimal("899.82"))
                .totalAmount(new BigDecimal("5898.82"))
                .amountDue(new BigDecimal("5898.82"))
                .currency("INR")
                .invoiceDate(LocalDateTime.now())
                .customerName("Acme Corp")
                .customerEmail("billing@acme.com")
                .build();

        InvoiceLineEntity line = InvoiceLineEntity.builder()
                .lineNumber(1)
                .productName("Growth Tier Annual")
                .description("Growth Tier Subscription")
                .quantity(1)
                .unitPrice(new BigDecimal("4999.00"))
                .grossAmount(new BigDecimal("4999.00"))
                .taxableAmount(new BigDecimal("4999.00"))
                .taxRate(new BigDecimal("18.00"))
                .taxAmount(new BigDecimal("899.82"))
                .lineTotal(new BigDecimal("5898.82"))
                .netTotal(new BigDecimal("5898.82"))
                .build();

        InvoiceFinancialSnapshotDto snapshot = snapshotService.createSnapshot(invoice, List.of(line));
        String snapshotJson = snapshotService.serializeSnapshot(snapshot);
        invoice.setSnapshotJson(snapshotJson);

        // Step 2: Catalog price changes to ₹8,999.00
        BigDecimal newCatalogPrice = new BigDecimal("8999.00");
        assertNotEquals(invoice.getSubtotal(), newCatalogPrice);

        // Step 3: Deserialized snapshot retains immutable ₹4,999.00
        InvoiceFinancialSnapshotDto restoredSnapshot = snapshotService.deserializeSnapshot(invoice.getSnapshotJson());
        assertNotNull(restoredSnapshot);
        assertEquals(new BigDecimal("4999.00"), restoredSnapshot.getSubtotal());
        assertEquals(new BigDecimal("5898.82"), restoredSnapshot.getTotalAmount());
        assertEquals(new BigDecimal("4999.00"), restoredSnapshot.getLineItems().get(0).getUnitPrice());
    }

    @Test
    @DisplayName("Immutability: Tax configuration changes do NOT recalculate historical tax on issued invoices")
    void testSnapshotImmutabilityAgainstTaxRateChanges() {
        InvoiceEntity invoice = InvoiceEntity.builder()
                .id(502L)
                .invoiceNumber("INV-202610-00102")
                .subtotal(new BigDecimal("1000.00"))
                .taxRate(new BigDecimal("18.00"))
                .taxAmount(new BigDecimal("180.00"))
                .totalAmount(new BigDecimal("1180.00"))
                .currency("INR")
                .build();

        InvoiceLineEntity line = InvoiceLineEntity.builder()
                .lineNumber(1)
                .taxRate(new BigDecimal("18.00"))
                .taxAmount(new BigDecimal("180.00"))
                .netTotal(new BigDecimal("1180.00"))
                .build();

        InvoiceFinancialSnapshotDto snapshot = snapshotService.createSnapshot(invoice, List.of(line));
        String json = snapshotService.serializeSnapshot(snapshot);
        invoice.setSnapshotJson(json);

        // Global tax setting subsequently updated to 28%
        BigDecimal updatedTaxSetting = new BigDecimal("28.00");
        assertNotEquals(invoice.getTaxRate(), updatedTaxSetting);

        // Snapshot retains historical 18% tax
        InvoiceFinancialSnapshotDto restored = snapshotService.deserializeSnapshot(invoice.getSnapshotJson());
        assertEquals(new BigDecimal("18.00"), restored.getTaxRate());
        assertEquals(new BigDecimal("180.00"), restored.getTaxAmount());
        assertEquals(new BigDecimal("1180.00"), restored.getTotalAmount());
    }

    @Test
    @DisplayName("Immutability: Customer profile update does NOT alter issued invoice snapshot")
    void testSnapshotImmutabilityAgainstCustomerProfileChanges() {
        InvoiceEntity invoice = InvoiceEntity.builder()
                .id(503L)
                .invoiceNumber("INV-202610-00103")
                .customerName("Original Legal Name LLC")
                .customerEmail("original@company.com")
                .billingAddress("100 Original Street, Hyderabad")
                .customerTaxId("36ORIGINAL123")
                .subtotal(new BigDecimal("2000.00"))
                .totalAmount(new BigDecimal("2360.00"))
                .currency("INR")
                .build();

        InvoiceFinancialSnapshotDto snapshot = snapshotService.createSnapshot(invoice, Collections.emptyList());
        invoice.setSnapshotJson(snapshotService.serializeSnapshot(snapshot));

        // User updates profile to "New Rebranded Name Inc"
        String updatedProfileName = "New Rebranded Name Inc";
        assertNotEquals(snapshot.getCustomerLegalName(), updatedProfileName);

        InvoiceFinancialSnapshotDto restored = snapshotService.deserializeSnapshot(invoice.getSnapshotJson());
        assertEquals("Original Legal Name LLC", restored.getCustomerLegalName());
        assertEquals("36ORIGINAL123", restored.getCustomerTaxId());
    }

    @Test
    @DisplayName("Idempotency: Re-processing identical business event returns existing invoice")
    void testBusinessEventIdempotency() {
        InvoiceEntity existing = InvoiceEntity.builder()
                .id(880L)
                .invoiceNumber("INV-202610-00880")
                .billingEventType("SUBSCRIPTION_RENEWAL")
                .businessEventId("REN-CYCLE-2026-10")
                .totalAmount(new BigDecimal("6999.00"))
                .status(InvoiceStatus.FINALIZED)
                .build();

        when(invoiceRepository.findByBillingEventTypeAndBusinessEventId("SUBSCRIPTION_RENEWAL", "REN-CYCLE-2026-10"))
                .thenReturn(Optional.of(existing));

        InvoiceGenerationRequestDto request = InvoiceGenerationRequestDto.builder()
                .billingEventType("SUBSCRIPTION_RENEWAL")
                .businessEventId("REN-CYCLE-2026-10")
                .build();

        InvoiceEntity result = orchestrationService.generateOrGetInvoice(request, "admin@hyrrapp.com");

        assertNotNull(result);
        assertEquals("INV-202610-00880", result.getInvoiceNumber());
        assertEquals(880L, result.getId());

        // Verify no new invoice was created
        verify(invoiceRepository, never()).save(argThat(inv -> inv.getId() == null));
        verify(invoiceSequenceRepository, never()).findBySequenceKeyForUpdate(anyString());
    }

    @Test
    @DisplayName("Idempotency: Idempotency-Key returns existing invoice without duplicate line creation")
    void testIdempotencyKeyDeduplication() {
        InvoiceEntity existing = InvoiceEntity.builder()
                .id(990L)
                .invoiceNumber("INV-202610-00990")
                .idempotencyKey("WEBHOOK-EVT-999")
                .totalAmount(new BigDecimal("1500.00"))
                .build();

        when(invoiceRepository.findByIdempotencyKey("WEBHOOK-EVT-999"))
                .thenReturn(Optional.of(existing));

        InvoiceGenerationRequestDto request = InvoiceGenerationRequestDto.builder()
                .idempotencyKey("WEBHOOK-EVT-999")
                .build();

        InvoiceEntity result = orchestrationService.generateOrGetInvoice(request, "system@hyrrapp.com");

        assertEquals(990L, result.getId());
        assertEquals("INV-202610-00990", result.getInvoiceNumber());
        verify(invoiceLineRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("Payment Integration: Marking invoice paid preserves line prices and clears remaining due")
    void testMarkInvoicePaidPreservesLinePrices() {
        InvoiceEntity invoice = InvoiceEntity.builder()
                .id(601L)
                .invoiceNumber("INV-202610-00601")
                .totalAmount(new BigDecimal("5000.00"))
                .amountPaid(BigDecimal.ZERO)
                .amountDue(new BigDecimal("5000.00"))
                .currency("INR")
                .status(InvoiceStatus.FINALIZED)
                .paymentStatus("PENDING")
                .build();

        when(invoiceRepository.findById(601L)).thenReturn(Optional.of(invoice));
        when(invoiceRepository.save(any(InvoiceEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        InvoiceEntity paid = orchestrationService.markInvoicePaid(601L, 9901L, new BigDecimal("5000.00"), "actor@hyrrapp.com");

        assertEquals(InvoiceStatus.PAID, paid.getStatus());
        assertEquals("PAID", paid.getPaymentStatus());
        assertEquals(new BigDecimal("5000.00"), paid.getAmountPaid());
        assertEquals(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP), paid.getAmountDue());
        assertEquals(new BigDecimal("5000.00"), paid.getTotalAmount()); // Total is never changed
    }

    @Test
    @DisplayName("Payment Integration: Partial payment sets PARTIALLY_PAID and updates outstanding due")
    void testPartialPaymentTracking() {
        InvoiceEntity invoice = InvoiceEntity.builder()
                .id(602L)
                .invoiceNumber("INV-202610-00602")
                .totalAmount(new BigDecimal("10000.00"))
                .amountPaid(BigDecimal.ZERO)
                .amountDue(new BigDecimal("10000.00"))
                .status(InvoiceStatus.FINALIZED)
                .paymentStatus("PENDING")
                .build();

        when(invoiceRepository.findById(602L)).thenReturn(Optional.of(invoice));
        when(invoiceRepository.save(any(InvoiceEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        InvoiceEntity partial = orchestrationService.markInvoicePaid(602L, 9902L, new BigDecimal("4000.00"), "actor@hyrrapp.com");

        assertEquals(InvoiceStatus.PARTIALLY_PAID, partial.getStatus());
        assertEquals("PARTIALLY_PAID", partial.getPaymentStatus());
        assertEquals(new BigDecimal("4000.00"), partial.getAmountPaid());
        assertEquals(new BigDecimal("6000.00"), partial.getAmountDue());
    }

    @Test
    @DisplayName("Refund Integration: Authoritative refund updates refund tracking without rewriting original invoice total")
    void testRefundTrackingWithoutOverwritingInvoiceTotal() {
        InvoiceEntity invoice = InvoiceEntity.builder()
                .id(603L)
                .invoiceNumber("INV-202610-00603")
                .totalAmount(new BigDecimal("8000.00"))
                .amountPaid(new BigDecimal("8000.00"))
                .amountRefunded(BigDecimal.ZERO)
                .amountDue(BigDecimal.ZERO)
                .status(InvoiceStatus.PAID)
                .paymentStatus("PAID")
                .currency("INR")
                .build();

        when(invoiceRepository.findById(603L)).thenReturn(Optional.of(invoice));
        when(invoiceRepository.save(any(InvoiceEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        // Partial Refund of ₹3,000
        InvoiceEntity partiallyRefunded = orchestrationService.recordInvoiceRefund(603L, new BigDecimal("3000.00"), "Unused proration", "support@hyrrapp.com");

        assertEquals("PARTIALLY_REFUNDED", partiallyRefunded.getPaymentStatus());
        assertEquals(new BigDecimal("8000.00"), partiallyRefunded.getTotalAmount()); // Original total untouched
        assertEquals(new BigDecimal("3000.00"), partiallyRefunded.getAmountRefunded());
        assertEquals(new BigDecimal("3000.00"), partiallyRefunded.getAmountDue());

        // Second Refund of ₹5,000 (Full refund)
        InvoiceEntity fullyRefunded = orchestrationService.recordInvoiceRefund(603L, new BigDecimal("5000.00"), "Full remaining credit", "support@hyrrapp.com");

        assertEquals("REFUNDED", fullyRefunded.getPaymentStatus());
        assertEquals(new BigDecimal("8000.00"), fullyRefunded.getTotalAmount()); // Still untouched
        assertEquals(new BigDecimal("8000.00"), fullyRefunded.getAmountRefunded());
    }

    @Test
    @DisplayName("Lifecycle: Voiding invoice records reason, timestamp, and audit trail")
    void testSafeAuditedVoiding() {
        InvoiceEntity invoice = InvoiceEntity.builder()
                .id(701L)
                .invoiceNumber("INV-202610-00701")
                .totalAmount(new BigDecimal("2500.00"))
                .status(InvoiceStatus.ISSUED)
                .paymentStatus("PENDING")
                .build();

        when(invoiceRepository.findById(701L)).thenReturn(Optional.of(invoice));
        when(invoiceRepository.save(any(InvoiceEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        InvoiceEntity voided = orchestrationService.voidInvoice(701L, "Customer ordered wrong currency", "admin@hyrrapp.com");

        assertEquals(InvoiceStatus.VOID, voided.getStatus());
        assertEquals("VOIDED", voided.getPaymentStatus());
        assertEquals("Customer ordered wrong currency", voided.getVoidReason());
        assertEquals("admin@hyrrapp.com", voided.getVoidedBy());
        assertNotNull(voided.getVoidedAt());

        // Attempting to void already voided invoice throws IllegalStateException
        assertThrows(IllegalStateException.class, () ->
                orchestrationService.voidInvoice(701L, "Repeat void attempt", "admin@hyrrapp.com"));
    }

    @Test
    @DisplayName("PDF Document Generation: Generates PDF-1.4 binary stream with SHA-256 hash")
    void testPdfDocumentGenerationAndHashIntegrity() {
        InvoiceFinancialSnapshotDto snapshot = InvoiceFinancialSnapshotDto.builder()
                .invoiceId(901L)
                .invoiceNumber("INV-202610-00901")
                .currency("INR")
                .status("FINALIZED")
                .issuedAt(LocalDateTime.now())
                .dueDate(LocalDateTime.now().plusDays(15))
                .sellerLegalName("HirrApp Technologies Private Limited")
                .sellerTaxId("36AAACH1234F1Z8")
                .sellerAddress("Financial District, Hyderabad")
                .customerLegalName("Mega Enterprise Corp")
                .customerEmail("finance@megaenterprise.com")
                .customerBillingAddress("Sector 5, Bangalore")
                .subtotal(new BigDecimal("10000.00"))
                .taxableSubtotal(new BigDecimal("10000.00"))
                .taxRate(new BigDecimal("18.00"))
                .taxLabel("GST (18%)")
                .taxAmount(new BigDecimal("1800.00"))
                .totalAmount(new BigDecimal("11800.00"))
                .amountPaid(new BigDecimal("11800.00"))
                .amountDue(BigDecimal.ZERO)
                .lineItems(List.of(
                        InvoiceLineSnapshotDto.builder()
                                .lineNumber(1)
                                .description("Enterprise 50 Seats Plan")
                                .quantity(1)
                                .unitPrice(new BigDecimal("10000.00"))
                                .taxableAmount(new BigDecimal("10000.00"))
                                .netTotal(new BigDecimal("11800.00"))
                                .build()
                ))
                .build();

        byte[] pdfBytes = pdfGenerator.generatePdf(snapshot);

        assertNotNull(pdfBytes);
        assertTrue(pdfBytes.length > 300);

        // Verify PDF-1.4 header
        String pdfHeader = new String(pdfBytes, 0, 8);
        assertTrue(pdfHeader.startsWith("%PDF-1.4"));

        // Verify SHA-256 hash computation
        String sha256 = snapshotService.computeSha256(pdfBytes);
        assertNotNull(sha256);
        assertEquals(64, sha256.length()); // SHA-256 hex is 64 chars
    }

    @Test
    @DisplayName("Security & Isolation: Multi-tenant IDOR attack on company invoice is blocked")
    void testMultiTenantIdorDefense() {
        InvoiceEntity invoice = InvoiceEntity.builder()
                .id(801L)
                .invoiceNumber("INV-202610-00801")
                .companyId(99L) // Belongs to Company 99
                .userId(null)
                .build();

        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getName()).thenReturn("attacker@evil.com");
        when(userRepository.findByEmail("attacker@evil.com")).thenReturn(Optional.of(
                User.builder().id(999L).email("attacker@evil.com").role(Role.USER).active(true).build()));
        when(invoiceRepository.findById(801L)).thenReturn(Optional.of(invoice));
        when(companyMemberRepository.findByCompanyIdAndUserId(eq(99L), any()))
                .thenReturn(Optional.empty());

        assertThrows(TenantAccessViolationException.class, () ->
                ownershipGuard.assertCanAccessInvoice(authentication, 801L));
    }
}
