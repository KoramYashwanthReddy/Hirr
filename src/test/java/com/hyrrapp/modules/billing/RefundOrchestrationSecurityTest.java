package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.idempotency.IdempotencyService;
import com.hyrrapp.modules.billing.payment.*;
import com.hyrrapp.modules.billing.refund.RefundApprovalService;
import com.hyrrapp.modules.billing.refund.RefundApprovalServiceImpl;
import com.hyrrapp.modules.billing.refund.RefundEligibilityService;
import com.hyrrapp.modules.billing.refund.RefundEligibilityServiceImpl;
import com.hyrrapp.modules.billing.refund.RefundOrchestrationServiceImpl;
import com.hyrrapp.modules.billing.refund.dto.RefundEligibilityResponseDto;
import com.hyrrapp.modules.billing.refund.dto.RefundRequestDto;
import com.hyrrapp.modules.billing.refund.dto.RefundResponseDto;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.service.BillingNotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class RefundOrchestrationSecurityTest {

    @Mock
    private RefundRepository refundRepository;

    @Mock
    private PaymentTransactionRepository transactionRepository;

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private CreditLedgerRepository creditLedgerRepository;

    @Mock
    private BillingAuditLogRepository auditLogRepository;

    @Mock
    private BillingSettingRepository settingRepository;

    @Mock
    private PaymentProviderRegistry providerRegistry;

    @Mock
    private PaymentProviderAdapter providerAdapter;

    @Mock
    private BillingNotificationService notificationService;

    @Mock
    private IdempotencyService idempotencyService;

    private RefundEligibilityService eligibilityService;
    private RefundApprovalService approvalService;
    private RefundOrchestrationServiceImpl orchestrationService;

    private PaymentTransactionEntity sampleTx;
    private InvoiceEntity sampleInvoice;

    @BeforeEach
    void setUp() {
        eligibilityService = new RefundEligibilityServiceImpl(
                transactionRepository,
                refundRepository,
                settingRepository,
                invoiceRepository
        );

        approvalService = new RefundApprovalServiceImpl(
                refundRepository,
                auditLogRepository
        );

        orchestrationService = new RefundOrchestrationServiceImpl(
                refundRepository,
                transactionRepository,
                invoiceRepository,
                subscriptionRepository,
                creditLedgerRepository,
                auditLogRepository,
                providerRegistry,
                eligibilityService,
                approvalService,
                notificationService,
                idempotencyService
        );

        sampleTx = PaymentTransactionEntity.builder()
                .id(100L)
                .transactionNo("TXN-10000000")
                .billingAccountId(50L)
                .customerId(10L)
                .amount(new BigDecimal("10000.00"))
                .currency("USD")
                .provider(PaymentProviderType.STRIPE)
                .providerPaymentId("ch_stripe_test123")
                .status(TransactionStatus.SUCCEEDED)
                .createdAt(LocalDateTime.now().minusDays(5))
                .build();

        sampleInvoice = InvoiceEntity.builder()
                .id(200L)
                .invoiceNumber("INV-2026-0001")
                .transactionId(100L)
                .billingAccountId(50L)
                .totalAmount(new BigDecimal("10000.00"))
                .paymentStatus("PAID")
                .status(InvoiceStatus.PAID)
                .build();

        when(transactionRepository.findById(100L)).thenReturn(Optional.of(sampleTx));
        when(invoiceRepository.findByTransactionId(100L)).thenReturn(Optional.of(sampleInvoice));
        when(providerRegistry.getAdapter(PaymentProviderType.STRIPE)).thenReturn(providerAdapter);
        lenient().when(idempotencyService.execute(anyString(), anyString(), any(), any(), any(), any(), any()))
                .thenAnswer(invocation -> ((java.util.function.Supplier<?>) invocation.getArgument(6)).get());
    }

    // =========================================================================
    // 1. ELIGIBILITY EVALUATION & BALANCE PROTECTION TESTS
    // =========================================================================

    @Test
    @DisplayName("Eligibility: Full refundable balance correctly calculated with no prior refunds")
    void testEligibilityFullBalance() {
        when(refundRepository.findByTransactionId(100L)).thenReturn(Collections.emptyList());

        RefundEligibilityResponseDto res = eligibilityService.evaluateEligibility(100L, 50L, new BigDecimal("6000.00"));

        assertTrue(res.isEligible());
        assertEquals(new BigDecimal("10000.00"), res.getOriginalAmount());
        assertEquals(new BigDecimal("10000.00").setScale(2, RoundingMode.HALF_UP), res.getRemainingRefundableAmount());
        assertTrue(res.isRequiresApproval(), "Amount > $5000 threshold must require approval");
    }

    @Test
    @DisplayName("Eligibility: Deducts both succeeded refunds and in-flight reservations from balance")
    void testEligibilityDeductsInFlightAndSucceeded() {
        RefundEntity succeededRef = RefundEntity.builder()
                .id(1L)
                .amount(new BigDecimal("3000.00"))
                .status(RefundStatus.SUCCEEDED)
                .build();
        RefundEntity inFlightRef = RefundEntity.builder()
                .id(2L)
                .amount(new BigDecimal("2000.00"))
                .status(RefundStatus.PROCESSING)
                .build();

        when(refundRepository.findByTransactionId(100L)).thenReturn(List.of(succeededRef, inFlightRef));

        RefundEligibilityResponseDto res = eligibilityService.evaluateEligibility(100L, 50L, new BigDecimal("4000.00"));

        assertTrue(res.isEligible());
        assertEquals(new BigDecimal("10000.00"), res.getOriginalAmount());
        assertEquals(new BigDecimal("3000.00"), res.getPriorRefundedAmount());
        assertEquals(new BigDecimal("2000.00"), res.getReservedAmount());
        assertEquals(new BigDecimal("5000.00").setScale(2, RoundingMode.HALF_UP), res.getRemainingRefundableAmount());
    }

    @Test
    @DisplayName("Eligibility: Rejects refund request exceeding remaining balance")
    void testEligibilityExceedsBalance() {
        RefundEntity succeededRef = RefundEntity.builder()
                .id(1L)
                .amount(new BigDecimal("8000.00"))
                .status(RefundStatus.SUCCEEDED)
                .build();

        when(refundRepository.findByTransactionId(100L)).thenReturn(List.of(succeededRef));

        // Requested 3000, but only 2000 remaining
        RefundEligibilityResponseDto res = eligibilityService.evaluateEligibility(100L, 50L, new BigDecimal("3000.00"));

        assertFalse(res.isEligible());
        assertTrue(res.getRejectionReasons().stream().anyMatch(r -> r.contains("exceeds remaining refundable balance")));
        assertEquals(new BigDecimal("2000.00").setScale(2, RoundingMode.HALF_UP), res.getRemainingRefundableAmount());
    }

    @Test
    @DisplayName("Eligibility: Rejects refund for failed or pending payment transactions")
    void testEligibilityNonSucceededTransaction() {
        sampleTx.setStatus(TransactionStatus.FAILED);

        RefundEligibilityResponseDto res = eligibilityService.evaluateEligibility(100L, 50L, new BigDecimal("100.00"));

        assertFalse(res.isEligible());
        assertTrue(res.getRejectionReasons().stream().anyMatch(r -> r.contains("Only SUCCEEDED or PARTIALLY_REFUNDED")));
    }

    @Test
    @DisplayName("Eligibility: Small refund under threshold does not require approval")
    void testEligibilityUnderThresholdNoApproval() {
        when(refundRepository.findByTransactionId(100L)).thenReturn(Collections.emptyList());

        RefundEligibilityResponseDto res = eligibilityService.evaluateEligibility(100L, 50L, new BigDecimal("150.00"));

        assertTrue(res.isEligible());
        assertFalse(res.isRequiresApproval(), "Refund below threshold should not mandate approval");
    }

    // =========================================================================
    // 2. SEPARATION OF DUTIES & APPROVAL POLICY TESTS
    // =========================================================================

    @Test
    @DisplayName("Security: Separation of duties blocks self-approval with SecurityException")
    void testSeparationOfDutiesBlocksSelfApproval() {
        RefundEntity pendingRefund = RefundEntity.builder()
                .id(1L)
                .refundNo("REF-001")
                .transactionId(100L)
                .amount(new BigDecimal("600.00"))
                .currency("USD")
                .status(RefundStatus.PENDING_APPROVAL)
                .approvalStatus(RefundApprovalStatus.PENDING)
                .requestedByUserId(99L)
                .initiatedBy("admin1@hirrapp.com")
                .build();

        when(refundRepository.findById(1L)).thenReturn(Optional.of(pendingRefund));

        // Admin 99 tries to approve refund requested by user 99
        assertThrows(SecurityException.class, () ->
                approvalService.approveRefund(1L, "Self-approving my own requested refund", 99L, "admin1@hirrapp.com")
        );

        verify(refundRepository, never()).save(argThat(r -> r.getApprovalStatus() == RefundApprovalStatus.APPROVED));
    }

    @Test
    @DisplayName("Security: Distinct administrator successfully approves refund and updates state")
    void testDistinctAdminSuccessfullyApproves() {
        RefundEntity pendingRefund = RefundEntity.builder()
                .id(1L)
                .refundNo("REF-001")
                .transactionId(100L)
                .amount(new BigDecimal("600.00"))
                .currency("USD")
                .status(RefundStatus.PENDING_APPROVAL)
                .approvalStatus(RefundApprovalStatus.PENDING)
                .requestedByUserId(99L)
                .initiatedBy("admin1@hirrapp.com")
                .build();

        when(refundRepository.findById(1L)).thenReturn(Optional.of(pendingRefund));
        when(refundRepository.save(any(RefundEntity.class))).thenAnswer(i -> i.getArgument(0));

        RefundEntity approved = approvalService.approveRefund(1L, "Approved after enterprise manager review", 101L, "finance_lead@hirrapp.com");

        assertEquals(RefundApprovalStatus.APPROVED, approved.getApprovalStatus());
        assertEquals(RefundStatus.APPROVED, approved.getStatus());
        assertEquals("finance_lead@hirrapp.com", approved.getApprovedBy());
        assertNotNull(approved.getApprovedAt());
        verify(auditLogRepository, times(1)).save(any());
    }

    @Test
    @DisplayName("Security: Distinct administrator rejects refund with reason and releases reservation")
    void testDistinctAdminRejectsRefund() {
        RefundEntity pendingRefund = RefundEntity.builder()
                .id(2L)
                .refundNo("REF-002")
                .transactionId(100L)
                .amount(new BigDecimal("600.00"))
                .currency("USD")
                .status(RefundStatus.PENDING_APPROVAL)
                .approvalStatus(RefundApprovalStatus.PENDING)
                .requestedByUserId(99L)
                .initiatedBy("admin1@hirrapp.com")
                .build();

        when(refundRepository.findById(2L)).thenReturn(Optional.of(pendingRefund));
        when(refundRepository.save(any(RefundEntity.class))).thenAnswer(i -> i.getArgument(0));

        RefundEntity rejected = approvalService.rejectRefund(2L, "Suspected fraudulent activity", 101L, "compliance@hirrapp.com");

        assertEquals(RefundApprovalStatus.REJECTED, rejected.getApprovalStatus());
        assertEquals(RefundStatus.REJECTED, rejected.getStatus());
        assertEquals("Suspected fraudulent activity", rejected.getRejectionReason());
    }

    // =========================================================================
    // 3. IDEMPOTENCY & CONCURRENCY PROTECTION TESTS
    // =========================================================================

    @Test
    @DisplayName("Idempotency: Replaying request with identical key and matching payload returns existing refund")
    void testIdempotencyReplayMatches() {
        RefundEntity existing = RefundEntity.builder()
                .id(10L)
                .refundNo("REF-IDEMP-01")
                .transactionId(100L)
                .billingAccountId(50L)
                .amount(new BigDecimal("200.00"))
                .currency("USD")
                .idempotencyKey("idemp_key_123")
                .status(RefundStatus.PROCESSING)
                .approvalStatus(RefundApprovalStatus.NOT_REQUIRED)
                .build();

        when(refundRepository.findByTransactionIdAndIdempotencyKey(100L, "idemp_key_123"))
                .thenReturn(Optional.of(existing));

        RefundRequestDto request = RefundRequestDto.builder()
                .transactionId(100L)
                .billingAccountId(50L)
                .amount(new BigDecimal("200.00"))
                .currency("USD")
                .reason("DUPLICATE_BILLING")
                .idempotencyKey("idemp_key_123")
                .build();

        RefundResponseDto res = orchestrationService.requestRefund(request, 10L, "customer@example.com", "127.0.0.1");

        assertNotNull(res);
        assertEquals("REF-IDEMP-01", res.getRefundNo());
        verify(refundRepository, never()).save(any(RefundEntity.class));
        verify(refundRepository).findByTransactionIdAndIdempotencyKey(100L, "idemp_key_123");
    }

    @Test
    @DisplayName("Idempotency: Replaying request with same key but mismatched amount throws IllegalStateException")
    void testIdempotencyMismatchedPayloadThrows() {
        RefundEntity existing = RefundEntity.builder()
                .id(10L)
                .refundNo("REF-IDEMP-01")
                .transactionId(100L)
                .billingAccountId(50L)
                .amount(new BigDecimal("200.00"))
                .currency("USD")
                .idempotencyKey("idemp_key_123")
                .status(RefundStatus.PROCESSING)
                .build();

        when(refundRepository.findByTransactionIdAndIdempotencyKey(100L, "idemp_key_123"))
                .thenReturn(Optional.of(existing));

        RefundRequestDto mismatchRequest = RefundRequestDto.builder()
                .transactionId(100L)
                .billingAccountId(50L)
                .amount(new BigDecimal("500.00")) // Mismatch!
                .currency("USD")
                .reason("DUPLICATE_BILLING")
                .idempotencyKey("idemp_key_123")
                .build();

        assertThrows(IllegalArgumentException.class, () ->
                orchestrationService.requestRefund(mismatchRequest, 10L, "customer@example.com", "127.0.0.1")
        );
    }

    // =========================================================================
    // 4. FAIL-CLOSED PROVIDER EXECUTION & RECONCILIATION ESCALATION
    // =========================================================================

    @Test
    @DisplayName("Fail-Closed: Provider timeout / network error transitions refund to REQUIRES_RECONCILIATION")
    void testFailClosedOnProviderNetworkTimeout() {
        RefundEntity approvedRefund = RefundEntity.builder()
                .id(15L)
                .refundNo("REF-TIMEOUT-01")
                .transactionId(100L)
                .billingAccountId(50L)
                .amount(new BigDecimal("100.00"))
                .currency("USD")
                .status(RefundStatus.APPROVED)
                .approvalStatus(RefundApprovalStatus.APPROVED)
                .build();

        when(refundRepository.findById(15L)).thenReturn(Optional.of(approvedRefund));
        when(refundRepository.save(any(RefundEntity.class))).thenAnswer(i -> i.getArgument(0));

        // Provider adapter throws PaymentProviderException with TIMEOUT
        when(providerAdapter.initiateRefund(any(PaymentRefundRequest.class)))
                .thenThrow(new PaymentProviderException(PaymentProviderType.STRIPE, PaymentErrorCategory.TIMEOUT, "Read timeout contacting payment gateway"));

        RefundResponseDto res = orchestrationService.submitApprovedRefund(15L, 201L, "sysadmin@hirrapp.com");

        assertEquals(RefundStatus.REQUIRES_RECONCILIATION, res.getStatus());
        assertEquals("NEEDS_INVESTIGATION", res.getReconciliationStatus());
        assertNotNull(res.getReconciliationNotes());
        assertTrue(res.getReconciliationNotes().contains("Read timeout contacting payment gateway"));
    }

    // =========================================================================
    // 5. WEBHOOK LEDGER SYNCHRONIZATION TESTS
    // =========================================================================

    @Test
    @DisplayName("Webhook: refund.processed updates Refund, PaymentTransaction, and Invoice statuses")
    void testWebhookSuccessfulLedgerSync() {
        RefundEntity inFlightRefund = RefundEntity.builder()
                .id(25L)
                .refundNo("REF-WH-001")
                .transactionId(100L)
                .billingAccountId(50L)
                .amount(new BigDecimal("10000.00")) // Full refund
                .currency("USD")
                .status(RefundStatus.PROCESSING)
                .approvalStatus(RefundApprovalStatus.NOT_REQUIRED)
                .providerRefundId("re_stripe_999")
                .build();

        when(refundRepository.findById(25L)).thenReturn(Optional.of(inFlightRefund));
        when(refundRepository.findByProviderRefundIdForUpdate("re_stripe_999")).thenReturn(Optional.of(inFlightRefund));
        when(refundRepository.saveAndFlush(any(RefundEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(transactionRepository.save(any(PaymentTransactionEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(invoiceRepository.save(any(InvoiceEntity.class))).thenAnswer(i -> i.getArgument(0));

        // When queried, refundRepository.findByTransactionId returns this succeeded refund
        RefundEntity succeededRef = RefundEntity.builder()
                .id(25L)
                .status(RefundStatus.SUCCEEDED)
                .amount(new BigDecimal("10000.00"))
                .build();
        when(refundRepository.findByTransactionId(100L)).thenReturn(List.of(succeededRef));

        orchestrationService.processWebhookRefund(
                PaymentProviderType.STRIPE,
                100L,
                "ch_stripe_test123",
                "re_stripe_999",
                "refund.processed",
                new BigDecimal("10000.00"),
                "USD",
                null
        );

        // Verify Refund status
        assertEquals(RefundStatus.SUCCEEDED, inFlightRefund.getStatus());

        // Verify Payment Transaction status updated to REFUNDED
        assertEquals(TransactionStatus.REFUNDED, sampleTx.getStatus());
        verify(transactionRepository).save(sampleTx);

        // Verify Invoice status updated to REFUNDED
        assertEquals("REFUNDED", sampleInvoice.getPaymentStatus());
        verify(invoiceRepository).save(sampleInvoice);
    }

    @Test
    @DisplayName("Webhook: partial refund sets Transaction and Invoice paymentStatus to PARTIALLY_REFUNDED")
    void testWebhookPartialRefundLedgerSync() {
        RefundEntity inFlightRefund = RefundEntity.builder()
                .id(26L)
                .refundNo("REF-WH-002")
                .transactionId(100L)
                .billingAccountId(50L)
                .amount(new BigDecimal("4000.00")) // Partial refund
                .currency("USD")
                .status(RefundStatus.PROCESSING)
                .approvalStatus(RefundApprovalStatus.NOT_REQUIRED)
                .providerRefundId("re_stripe_partial")
                .build();

        when(refundRepository.findById(26L)).thenReturn(Optional.of(inFlightRefund));
        when(refundRepository.findByProviderRefundIdForUpdate("re_stripe_partial")).thenReturn(Optional.of(inFlightRefund));
        when(refundRepository.saveAndFlush(any(RefundEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(transactionRepository.save(any(PaymentTransactionEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(invoiceRepository.save(any(InvoiceEntity.class))).thenAnswer(i -> i.getArgument(0));

        // Total succeeded = 4000 < 10000 original
        RefundEntity partialRef = RefundEntity.builder()
                .id(26L)
                .status(RefundStatus.SUCCEEDED)
                .amount(new BigDecimal("4000.00"))
                .build();
        when(refundRepository.findByTransactionId(100L)).thenReturn(List.of(partialRef));

        orchestrationService.processWebhookRefund(
                PaymentProviderType.STRIPE,
                100L,
                "ch_stripe_test123",
                "re_stripe_partial",
                "refund.processed",
                new BigDecimal("4000.00"),
                "USD",
                null
        );

        assertEquals(RefundStatus.SUCCEEDED, inFlightRefund.getStatus());
        assertEquals(TransactionStatus.PARTIALLY_REFUNDED, sampleTx.getStatus());
        assertEquals("PARTIALLY_REFUNDED", sampleInvoice.getPaymentStatus());
    }

    @Test
    @DisplayName("Webhook: refund.created binds provider identity but does not finalize or post the refund")
    void testRefundCreatedRemainsInFlight() {
        RefundEntity requested = RefundEntity.builder()
                .id(27L).refundNo("REF-WH-CREATED").transactionId(100L)
                .amount(new BigDecimal("4000.00")).currency("USD")
                .status(RefundStatus.SUBMISSION_PENDING).build();
        when(refundRepository.findByProviderRefundIdForUpdate("re_stripe_created")).thenReturn(Optional.empty());
        when(refundRepository.findByTransactionId(100L)).thenReturn(List.of(requested));
        when(refundRepository.save(any(RefundEntity.class))).thenAnswer(i -> i.getArgument(0));

        boolean handled = orchestrationService.processWebhookRefund(
                PaymentProviderType.STRIPE, 100L, "ch_stripe_test123", "re_stripe_created",
                "refund.created", new BigDecimal("4000.00"), "USD", null);

        assertTrue(handled);
        assertEquals(RefundStatus.PROCESSING, requested.getStatus());
        assertEquals("re_stripe_created", requested.getProviderRefundId());
        verify(refundRepository).save(requested);
        verify(refundRepository, never()).saveAndFlush(any(RefundEntity.class));
    }

    @Test
    @DisplayName("Webhook: provider amount mismatch moves reserved refund to reconciliation")
    void testRefundAmountMismatchRequiresReconciliation() {
        RefundEntity requested = RefundEntity.builder()
                .id(28L).refundNo("REF-WH-MISMATCH").transactionId(100L)
                .amount(new BigDecimal("4000.00")).currency("USD")
                .status(RefundStatus.PROCESSING).build();
        when(refundRepository.findByProviderRefundIdForUpdate("re_stripe_mismatch")).thenReturn(Optional.of(requested));
        when(refundRepository.findById(28L)).thenReturn(Optional.of(requested));

        boolean handled = orchestrationService.processWebhookRefund(
                PaymentProviderType.STRIPE, 100L, "ch_stripe_test123", "re_stripe_mismatch",
                "refund.processed", new BigDecimal("3000.00"), "USD", null);

        assertFalse(handled);
        assertEquals(RefundStatus.REQUIRES_RECONCILIATION, requested.getStatus());
        assertEquals("PROVIDER_REFUND_DETAILS_MISMATCH", requested.getFailureCategory());
        verify(refundRepository, never()).saveAndFlush(any(RefundEntity.class));
    }
}
