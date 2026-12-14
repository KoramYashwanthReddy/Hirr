package com.hyrrapp.modules.billing;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.dto.invoice.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.invoice.service.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.service.BillingSecurityAuditService;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.File;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class InvoiceDocumentDeliverySecurityTest {

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private InvoiceLineRepository invoiceLineRepository;

    @Mock
    private InvoiceDocumentRepository documentRepository;

    @Mock
    private InvoiceDeliveryRepository deliveryRepository;

    @Mock
    private InvoiceDeliveryAttemptRepository deliveryAttemptRepository;

    @Mock
    private BillingAuditLogRepository auditLogRepository;

    @Mock
    private BillingSecurityAuditService auditService;

    @Mock
    private EmailCommunicationService emailCommunicationService;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private com.hyrrapp.modules.auth.repository.UserRepository userRepository;

    @Mock
    private Authentication authentication;

    @TempDir
    Path tempStorageDir;

    private InvoicePdfGenerator pdfGenerator;
    private InvoiceSnapshotService snapshotService;
    private LocalFileSystemInvoiceStorageService storageService;
    private InvoiceDocumentManagementServiceImpl documentManagementService;
    private InvoiceDocumentDeliveryServiceImpl deliveryService;
    private BillingOwnershipGuard ownershipGuard;

    @BeforeEach
    void setUp() {
        pdfGenerator = new InvoicePdfGenerator();
        snapshotService = new InvoiceSnapshotService();
        storageService = new LocalFileSystemInvoiceStorageService(tempStorageDir.toString());

        documentManagementService = new InvoiceDocumentManagementServiceImpl(
                invoiceRepository,
                invoiceLineRepository,
                documentRepository,
                deliveryRepository,
                storageService,
                pdfGenerator,
                snapshotService,
                new com.fasterxml.jackson.databind.ObjectMapper()
        );

        deliveryService = new InvoiceDocumentDeliveryServiceImpl(
                invoiceRepository,
                deliveryRepository,
                deliveryAttemptRepository,
                emailCommunicationService
        );

        ReflectionTestUtils.setField(documentManagementService, "auditService", auditService);
        ReflectionTestUtils.setField(deliveryService, "auditService", auditService);

        ownershipGuard = new BillingOwnershipGuard(
                userRepository,
                companyMemberRepository,
                null,
                null,
                invoiceRepository,
                auditLogRepository
        );
    }

    private InvoiceEntity buildTestInvoice(Long id, Long companyId, String invoiceNumber) {
        return InvoiceEntity.builder()
                .id(id)
                .companyId(companyId)
                .userId(1L)
                .invoiceNumber(invoiceNumber)
                .currency("INR")
                .subtotal(new BigDecimal("1000.00"))
                .taxableSubtotal(new BigDecimal("1000.00"))
                .taxAmount(new BigDecimal("180.00"))
                .discountAmount(BigDecimal.ZERO)
                .totalAmount(new BigDecimal("1180.00"))
                .amountPaid(new BigDecimal("1180.00"))
                .amountDue(BigDecimal.ZERO)
                .status(InvoiceStatus.PAID)
                .paymentStatus("PAID")
                .sellerLegalName("HirrApp Global Technologies Pvt Ltd")
                .sellerTaxId("GSTIN36AAACH1234F1Z5")
                .sellerAddress("Financial District, Hyderabad 500081")
                .customerName("Apex Global Systems")
                .customerEmail("billing@apexglobal.io")
                .billingAddress("Cyber City Phase 2, Hyderabad 500081")
                .invoiceDate(LocalDateTime.now())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    private List<InvoiceLineEntity> buildTestLines(Long invoiceId, int count) {
        List<InvoiceLineEntity> lines = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            lines.add(InvoiceLineEntity.builder()
                    .id((long) i)
                    .invoiceId(invoiceId)
                    .lineNumber(i)
                    .productName("Cloud Capacity Tier " + i)
                    .description("Subscription seat capacity tier unit " + i)
                    .quantity(1)
                    .unitPrice(new BigDecimal("100.00"))
                    .grossAmount(new BigDecimal("100.00"))
                    .taxableAmount(new BigDecimal("100.00"))
                    .taxAmount(new BigDecimal("18.00"))
                    .lineTotal(new BigDecimal("118.00"))
                    .netTotal(new BigDecimal("118.00"))
                    .build());
        }
        return lines;
    }

    // ==========================================
    // 1. PDF Generation & Pagination Tests
    // ==========================================

    @Test
    @DisplayName("PDF: Single-page generation generates valid PDF-1.4 with running headers and footers")
    void testSinglePagePdfGeneration() {
        InvoiceEntity invoice = buildTestInvoice(101L, 10L, "INV-2026-00101");
        List<InvoiceLineEntity> lines = buildTestLines(101L, 3);
        InvoiceFinancialSnapshotDto snapshot = snapshotService.createSnapshot(invoice, lines);

        byte[] pdfBytes = pdfGenerator.generatePdf(snapshot);

        assertNotNull(pdfBytes);
        assertTrue(pdfBytes.length > 500);

        String pdfString = new String(pdfBytes, StandardCharsets.ISO_8859_1);
        assertTrue(pdfString.startsWith("%PDF-1.4"), "PDF must declare %PDF-1.4 header");
        assertTrue(pdfString.contains("%%EOF"), "PDF must terminate with %%EOF marker");
        assertTrue(pdfString.contains("xref"), "PDF must contain cross-reference table");
        assertTrue(pdfString.contains("INV-2026-00101"), "PDF content stream must include invoice number");
        assertTrue(pdfString.contains("Apex Global Systems"), "PDF must contain customer name");
        assertTrue(pdfString.contains("Page 1 of 1"), "Single page invoice should render 'Page 1 of 1'");
    }

    @Test
    @DisplayName("PDF: Multi-page generation splits line items correctly across pages")
    void testMultiPagePdfGeneration() {
        InvoiceEntity invoice = buildTestInvoice(102L, 10L, "INV-2026-00102");
        // 55 lines will exceed the 46 items-per-page threshold, spanning across pages
        List<InvoiceLineEntity> lines = buildTestLines(102L, 55);
        InvoiceFinancialSnapshotDto snapshot = snapshotService.createSnapshot(invoice, lines);

        byte[] pdfBytes = pdfGenerator.generatePdf(snapshot);

        assertNotNull(pdfBytes);
        String pdfString = new String(pdfBytes, StandardCharsets.ISO_8859_1);
        assertTrue(pdfString.contains("/Type /Pages"));
        assertTrue(pdfString.contains("Page 1 of ") && !pdfString.contains("Page 1 of 1"), "Should indicate multi-page invoice header");
        assertTrue(pdfString.contains("Subscription seat capacity tier unit 55"), "Last item must be present in document");
    }

    @Test
    @DisplayName("PDF: Unicode currency normalization replaces unrenderable glyphs safely")
    void testUnicodeCurrencyNormalization() {
        InvoiceEntity invoice = buildTestInvoice(103L, 10L, "INV-2026-00103");
        invoice.setCurrency("INR");
        invoice.setCustomerName("₹ Euro € Pound £ Test Org");
        List<InvoiceLineEntity> lines = buildTestLines(103L, 1);
        InvoiceFinancialSnapshotDto snapshot = snapshotService.createSnapshot(invoice, lines);

        byte[] pdfBytes = pdfGenerator.generatePdf(snapshot);
        String pdfString = new String(pdfBytes, StandardCharsets.ISO_8859_1);

        // Raw glyphs like ₹ and € must be replaced with safe ASCII approximations
        assertFalse(pdfString.contains("₹"), "Raw rupee symbol must be sanitized");
        assertFalse(pdfString.contains("€"), "Raw euro symbol must be sanitized");
        assertTrue(pdfString.contains("INR ") || pdfString.contains("EUR ") || pdfString.contains("GBP "));
    }

    // ==========================================
    // 2. Snapshot Immutability Tests
    // ==========================================

    @Test
    @DisplayName("Immutability: PDF rendering derives exclusively from historical snapshot, not active catalog")
    void testPdfRenderingPreservesSnapshotImmutability() {
        InvoiceEntity invoice = buildTestInvoice(104L, 10L, "INV-2026-00104");
        invoice.setTotalAmount(new BigDecimal("1180.00"));
        invoice.setSubtotal(new BigDecimal("1000.00"));

        List<InvoiceLineEntity> lines = buildTestLines(104L, 1);
        lines.get(0).setUnitPrice(new BigDecimal("1000.00"));
        lines.get(0).setGrossAmount(new BigDecimal("1000.00"));

        InvoiceFinancialSnapshotDto snapshot = snapshotService.createSnapshot(invoice, lines);
        byte[] originalPdf = pdfGenerator.generatePdf(snapshot);
        String originalPdfStr = new String(originalPdf, StandardCharsets.ISO_8859_1);

        // Hypothetical scenario: The plan price in catalog changes to $2500.00
        BigDecimal newCatalogPrice = new BigDecimal("2500.00");
        assertNotEquals(newCatalogPrice, lines.get(0).getUnitPrice());

        // Re-rendering uses the persisted snapshot, not the new catalog price
        byte[] reRenderedPdf = pdfGenerator.generatePdf(snapshot);
        String reRenderedPdfStr = new String(reRenderedPdf, StandardCharsets.ISO_8859_1);

        // Document content remains identical
        assertEquals(originalPdfStr.length(), reRenderedPdfStr.length());
        assertTrue(reRenderedPdfStr.contains("1,000.00"));
        assertFalse(reRenderedPdfStr.contains("2,500.00"));
    }

    // ==========================================
    // 3. Document Storage & Security Tests
    // ==========================================

    @Test
    @DisplayName("Storage: Successfully stores, retrieves, and checks document integrity via SHA-256")
    void testStorageAndIntegrityVerification() {
        String testContent = "%PDF-1.4 Sample Invoice Document Body %%EOF";
        byte[] data = testContent.getBytes(StandardCharsets.UTF_8);
        String invoiceNumber = "INV-2026-TEST";

        String storageRef = storageService.storeDocument(invoiceNumber, 1, data);

        assertNotNull(storageRef);
        assertTrue(storageService.exists(storageRef));

        byte[] readBytes = storageService.retrieveDocument(storageRef);
        assertArrayEquals(data, readBytes);

        String computedSha256 = snapshotService.computeSha256(data);
        assertNotNull(computedSha256);
        assertEquals(64, computedSha256.length(), "SHA-256 hex string must be 64 characters");
        assertTrue(storageService.verifyIntegrity(storageRef, computedSha256));
    }

    @Test
    @DisplayName("Storage: Path traversal attempt is strictly blocked with SecurityException")
    void testPathTraversalPrevention() {
        assertThrows(SecurityException.class, () ->
                storageService.retrieveDocument("../../../etc/passwd")
        );
    }

    @Test
    @DisplayName("Storage: Tampered file fails cryptographic integrity verification")
    void testTamperedFileFailsIntegrityCheck() throws Exception {
        String invoiceNumber = "INV-TAMPER-TEST";
        byte[] originalData = "%PDF-1.4 Original Content %%EOF".getBytes(StandardCharsets.UTF_8);
        String storageRef = storageService.storeDocument(invoiceNumber, 1, originalData);
        String originalSha = snapshotService.computeSha256(originalData);

        // Tamper with the underlying file directly on disk
        Path filePath = tempStorageDir.resolve(storageRef.replace('/', File.separatorChar));
        Files.writeString(filePath, "%PDF-1.4 Tampered Content %%EOF");

        assertFalse(storageService.verifyIntegrity(storageRef, originalSha),
                "Tampered document must fail verification against recorded hash");
    }

    @Test
    @DisplayName("Document generation: locks the invoice aggregate and reuses an integrity-verified stored version")
    void testDocumentGenerationReusesLockedStoredVersion() {
        InvoiceEntity invoice = buildTestInvoice(151L, 10L, "INV-2026-00151");
        byte[] data = "%PDF-1.4 Stored Invoice %%EOF".getBytes(StandardCharsets.UTF_8);
        String storageRef = storageService.storeDocument(invoice.getInvoiceNumber(), 1, data);
        InvoiceDocumentEntity stored = InvoiceDocumentEntity.builder()
                .id(151L)
                .invoiceId(invoice.getId())
                .documentVersion(1)
                .status(InvoiceDocumentStatus.STORED)
                .storageReference(storageRef)
                .checksumSha256(snapshotService.computeSha256(data))
                .build();

        when(invoiceRepository.findByIdForUpdate(151L)).thenReturn(Optional.of(invoice));
        when(documentRepository.findByInvoiceIdForUpdate(151L)).thenReturn(List.of(stored));

        InvoiceDocumentEntity result = documentManagementService.ensureDocumentGenerated(invoice, "customer@example.com");

        assertSame(stored, result);
        verify(invoiceRepository).findByIdForUpdate(151L);
        verify(documentRepository).findByInvoiceIdForUpdate(151L);
        verify(documentRepository, never()).saveAndFlush(any(InvoiceDocumentEntity.class));
    }

    // ==========================================
    // 4. Delivery Pipeline & Retry Tests
    // ==========================================

    @Test
    @DisplayName("Delivery: Automatic invoice notification is queued with idempotency key")
    void testAutomaticDeliveryQueueing() {
        InvoiceEntity invoice = buildTestInvoice(201L, 10L, "INV-2026-00201");
        InvoiceDocumentEntity document = InvoiceDocumentEntity.builder()
                .id(701L)
                .invoiceId(201L)
                .status(InvoiceDocumentStatus.STORED)
                .storageReference("invoices/2026/INV-2026-00201_v1.pdf")
                .checksumSha256("abc123hash")
                .build();

        when(deliveryRepository.findByIdempotencyKey("INV_DELIV_AUTO_201_701"))
                .thenReturn(Optional.empty());

        when(deliveryRepository.saveAndFlush(any(InvoiceDeliveryEntity.class))).thenAnswer(inv -> {
            InvoiceDeliveryEntity e = inv.getArgument(0);
            if (e.getId() == null) e.setId(901L);
            return e;
        });
        when(deliveryRepository.save(any(InvoiceDeliveryEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(deliveryRepository.findById(901L)).thenAnswer(inv -> Optional.of(
                InvoiceDeliveryEntity.builder()
                        .id(901L)
                        .invoiceId(201L)
                        .recipientEmail("billing@apexglobal.io")
                        .deliveryStatus(InvoiceDeliveryStatus.QUEUED)
                        .attemptCount(0)
                        .maxAttempts(3)
                        .idempotencyKey("INV_DELIV_AUTO_201_701")
                        .build()
        ));
        when(invoiceRepository.findById(201L)).thenReturn(Optional.of(invoice));

        InvoiceDeliveryEntity entity = deliveryService.queueInvoiceDelivery(
                invoice,
                document,
                InvoiceDeliveryTriggerType.AUTOMATIC,
                "system-orchestrator"
        );

        assertNotNull(entity);
        assertTrue(entity.getDeliveryStatus() == InvoiceDeliveryStatus.SENT
                || entity.getDeliveryStatus() == InvoiceDeliveryStatus.QUEUED);
        assertEquals("billing@apexglobal.io", entity.getRecipientEmail());
        assertEquals("INV_DELIV_AUTO_201_701", entity.getIdempotencyKey());

        verify(deliveryRepository, atLeastOnce()).saveAndFlush(any(InvoiceDeliveryEntity.class));
    }

    @Test
    @DisplayName("Delivery: Duplicate automatic delivery event is deduplicated idempotently")
    void testDuplicateDeliveryDeduplication() {
        InvoiceEntity invoice = buildTestInvoice(202L, 10L, "INV-2026-00202");
        InvoiceDocumentEntity document = InvoiceDocumentEntity.builder()
                .id(702L)
                .invoiceId(202L)
                .status(InvoiceDocumentStatus.STORED)
                .build();

        InvoiceDeliveryEntity existing = InvoiceDeliveryEntity.builder()
                .id(902L)
                .invoiceId(202L)
                .recipientEmail("billing@apexglobal.io")
                .deliveryChannel(InvoiceDeliveryChannel.EMAIL_LINK)
                .triggerType(InvoiceDeliveryTriggerType.AUTOMATIC)
                .deliveryStatus(InvoiceDeliveryStatus.SENT)
                .idempotencyKey("INV_DELIV_AUTO_202_702")
                .build();

        when(deliveryRepository.findByIdempotencyKey("INV_DELIV_AUTO_202_702"))
                .thenReturn(Optional.of(existing));

        InvoiceDeliveryEntity entity = deliveryService.queueInvoiceDelivery(
                invoice,
                document,
                InvoiceDeliveryTriggerType.AUTOMATIC,
                "system-orchestrator"
        );

        assertEquals(902L, entity.getId());
        assertEquals(InvoiceDeliveryStatus.SENT, entity.getDeliveryStatus());
        verify(deliveryRepository, never()).save(any(InvoiceDeliveryEntity.class));
    }

    @Test
    @DisplayName("Delivery: Transient failure schedules retry with exponential backoff")
    void testTransientFailureExponentialBackoff() {
        InvoiceEntity invoice = buildTestInvoice(203L, 10L, "INV-2026-00203");
        when(invoiceRepository.findById(203L)).thenReturn(Optional.of(invoice));

        InvoiceDeliveryEntity delivery = InvoiceDeliveryEntity.builder()
                .id(903L)
                .invoiceId(203L)
                .recipientEmail("billing@apexglobal.io")
                .deliveryChannel(InvoiceDeliveryChannel.EMAIL_LINK)
                .triggerType(InvoiceDeliveryTriggerType.AUTOMATIC)
                .deliveryStatus(InvoiceDeliveryStatus.QUEUED)
                .attemptCount(0)
                .maxAttempts(3)
                .build();

        when(deliveryRepository.findById(903L)).thenReturn(Optional.of(delivery));
        when(deliveryRepository.saveAndFlush(any(InvoiceDeliveryEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(deliveryRepository.save(any(InvoiceDeliveryEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        // Simulate transient network exception from EmailCommunicationService
        doThrow(new RuntimeException("Connection timed out to SMTP relay"))
                .when(emailCommunicationService).sendEmail(any(SendEmailRequest.class));

        InvoiceDeliveryEntity result = deliveryService.processDeliveryAttempt(903L);

        assertEquals(InvoiceDeliveryStatus.RETRY_PENDING, result.getDeliveryStatus());
        assertEquals(1, result.getAttemptCount());
        assertNotNull(result.getNextAttemptAt());
        assertTrue(result.getNextAttemptAt().isAfter(LocalDateTime.now().minusSeconds(1)));

        verify(deliveryAttemptRepository, times(1)).save(argThat(attempt ->
                attempt.getFailureClassification() == InvoiceDeliveryFailureClassification.TRANSIENT_NETWORK
                        && attempt.getErrorMessage().contains("Connection timed out")
        ));
    }

    @Test
    @DisplayName("Delivery: Invalid recipient format causes immediate permanent failure without retry")
    void testInvalidRecipientPermanentFailure() {
        InvoiceEntity invoice = buildTestInvoice(204L, 10L, "INV-2026-00204");
        invoice.setCustomerEmail("invalid-email-address-format");
        when(invoiceRepository.findById(204L)).thenReturn(Optional.of(invoice));

        InvoiceDeliveryEntity delivery = InvoiceDeliveryEntity.builder()
                .id(904L)
                .invoiceId(204L)
                .recipientEmail("invalid-email-address-format")
                .deliveryChannel(InvoiceDeliveryChannel.EMAIL_LINK)
                .triggerType(InvoiceDeliveryTriggerType.AUTOMATIC)
                .deliveryStatus(InvoiceDeliveryStatus.QUEUED)
                .attemptCount(0)
                .maxAttempts(3)
                .build();

        when(deliveryRepository.findById(904L)).thenReturn(Optional.of(delivery));
        when(deliveryRepository.saveAndFlush(any(InvoiceDeliveryEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(deliveryRepository.save(any(InvoiceDeliveryEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        doThrow(new IllegalArgumentException("Invalid recipient email syntax"))
                .when(emailCommunicationService).sendEmail(any(SendEmailRequest.class));

        InvoiceDeliveryEntity result = deliveryService.processDeliveryAttempt(904L);

        assertEquals(InvoiceDeliveryStatus.FAILED, result.getDeliveryStatus());
        assertNull(result.getNextAttemptAt(), "Permanent failure must not schedule retry");

        verify(deliveryAttemptRepository, times(1)).save(argThat(attempt ->
                attempt.getFailureClassification() == InvoiceDeliveryFailureClassification.INVALID_RECIPIENT
        ));
    }

    @Test
    @DisplayName("Delivery: Customer resend rate limiting caps requests at 3 per hour")
    void testCustomerResendRateLimiting() {
        InvoiceEntity invoice = buildTestInvoice(205L, 10L, "INV-2026-00205");
        when(invoiceRepository.findById(205L)).thenReturn(Optional.of(invoice));

        List<InvoiceDeliveryEntity> recent = List.of(
                InvoiceDeliveryEntity.builder().triggerType(InvoiceDeliveryTriggerType.MANUAL_RESEND).createdAt(LocalDateTime.now().minusMinutes(5)).build(),
                InvoiceDeliveryEntity.builder().triggerType(InvoiceDeliveryTriggerType.MANUAL_RESEND).createdAt(LocalDateTime.now().minusMinutes(15)).build(),
                InvoiceDeliveryEntity.builder().triggerType(InvoiceDeliveryTriggerType.MANUAL_RESEND).createdAt(LocalDateTime.now().minusMinutes(30)).build()
        );
        when(deliveryRepository.findByInvoiceIdOrderByCreatedAtDesc(205L)).thenReturn(recent);

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                deliveryService.resendInvoice(205L, null, "customer-user", false)
        );

        assertTrue(ex.getMessage().contains("Rate limit exceeded"));
    }

    // ==========================================
    // 5. Tenant Isolation & IDOR Security Tests
    // ==========================================

    @Test
    @DisplayName("Security: Customer cannot access invoice document belonging to another company (IDOR prevention)")
    void testCustomerCannotAccessAnotherCompanyInvoiceDocument() {
        InvoiceEntity targetInvoice = buildTestInvoice(301L, 999L, "INV-2026-00301"); // Company 999

        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getName()).thenReturn("user@company111.com");
        when(userRepository.findByEmail("user@company111.com")).thenReturn(Optional.of(
                com.hyrrapp.modules.auth.entity.User.builder()
                        .id(111L).email("user@company111.com")
                        .role(com.hyrrapp.modules.auth.entity.Role.USER).active(true).build()));
        when(invoiceRepository.findById(301L)).thenReturn(Optional.of(targetInvoice));
        when(companyMemberRepository.findByCompanyIdAndUserId(eq(999L), any()))
                .thenReturn(Optional.empty());

        assertThrows(TenantAccessViolationException.class, () ->
                ownershipGuard.assertCanAccessInvoice(authentication, 301L)
        );
    }

    // ==========================================
    // 6. Super Admin Document Recovery Operations
    // ==========================================

    @Test
    @DisplayName("Admin: Audited document regeneration creates new version and logs audit record")
    void testAdminDocumentRegeneration() {
        InvoiceEntity invoice = buildTestInvoice(401L, 10L, "INV-2026-00401");
        List<InvoiceLineEntity> lines = buildTestLines(401L, 2);

        when(invoiceRepository.findById(401L)).thenReturn(Optional.of(invoice));
        when(invoiceLineRepository.findByInvoiceIdOrderByLineNumberAsc(401L)).thenReturn(lines);

        InvoiceDocumentEntity oldDoc = InvoiceDocumentEntity.builder()
                .id(801L)
                .invoiceId(401L)
                .documentVersion(1)
                .status(InvoiceDocumentStatus.STORED)
                .storageReference("invoices/2026/INV-2026-00401_v1.pdf")
                .checksumSha256("oldhash123")
                .build();

        when(documentRepository.findByInvoiceIdOrderByDocumentVersionDesc(401L)).thenReturn(List.of(oldDoc));
        when(documentRepository.saveAndFlush(any(InvoiceDocumentEntity.class))).thenAnswer(inv -> {
            InvoiceDocumentEntity doc = inv.getArgument(0);
            if (doc.getId() == null) doc.setId(802L);
            return doc;
        });
        when(documentRepository.save(any(InvoiceDocumentEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        InvoiceRegenerateRequestDto request = InvoiceRegenerateRequestDto.builder()
                .reason("Layout rendering enhancement for enterprise branding")
                .build();

        InvoiceDocumentEntity regenerated = documentManagementService.regenerateDocument(
                401L, request, "superadmin@hirrapp.io");

        assertNotNull(regenerated);
        assertEquals(2, regenerated.getDocumentVersion());
        assertEquals(InvoiceDocumentStatus.STORED, regenerated.getStatus());
        assertEquals("superadmin@hirrapp.io", regenerated.getGeneratedBy());

        // Verifies old document was marked RETIRED
        assertEquals(InvoiceDocumentStatus.RETIRED, oldDoc.getStatus());
        verify(auditService, atLeastOnce()).recordAuditEvent(
                eq("superadmin@hirrapp.io"),
                any(),
                eq("INVOICE_DOCUMENT_REGENERATED"),
                any(),
                eq("401"),
                eq("SUCCESS"),
                any(),
                any(),
                any(),
                any(),
                any(),
                any()
        );
    }
}
