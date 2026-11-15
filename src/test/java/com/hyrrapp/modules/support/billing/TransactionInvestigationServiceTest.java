package com.hyrrapp.modules.support.billing;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.InvoiceRepository;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.webhook.BillingWebhookEventEntity;
import com.hyrrapp.modules.billing.webhook.BillingWebhookEventRepository;
import com.hyrrapp.modules.billing.webhook.WebhookProcessingStatus;
import com.hyrrapp.modules.support.billing.dto.*;
import com.hyrrapp.modules.support.billing.entity.BillingPaymentReceiptEntity;
import com.hyrrapp.modules.support.billing.entity.SupportTransactionInvestigationEntity;
import com.hyrrapp.modules.support.billing.entity.SupportTransactionInvestigationEventEntity;
import com.hyrrapp.modules.support.billing.entity.SupportTransactionInvestigationNoteEntity;
import com.hyrrapp.modules.support.billing.repository.*;
import com.hyrrapp.modules.support.billing.sanitizer.BillingSecretSanitizer;
import com.hyrrapp.modules.support.billing.service.impl.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionInvestigationServiceTest {

    @Mock
    private PaymentTransactionRepository paymentTransactionRepository;

    @Mock
    private SupportTransactionInvestigationRepository investigationRepository;

    @Mock
    private SupportTransactionInvestigationNoteRepository noteRepository;

    @Mock
    private SupportTransactionInvestigationEventRepository eventRepository;

    @Mock
    private BillingPaymentReceiptRepository receiptRepository;

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private SupportBillingCaseRepository billingCaseRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private SubscriptionPlanRepository subscriptionPlanRepository;

    @Mock
    private BillingWebhookEventRepository webhookEventRepository;

    @Spy
    private BillingSecretSanitizer sanitizer = new BillingSecretSanitizer();

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private PaymentTransactionInvestigationServiceImpl investigationService;

    @InjectMocks
    private PaymentFailureDiagnosisServiceImpl diagnosisService;

    @InjectMocks
    private TransactionStatusVerificationServiceImpl verificationService;

    @InjectMocks
    private InvoiceReceiptVerificationServiceImpl invoiceReceiptService;

    @InjectMocks
    private TransactionRelationshipServiceImpl relationshipService;

    private UserPrincipal specialistPrincipal;
    private UserPrincipal auditorPrincipal;

    @BeforeEach
    void setUp() {
        specialistPrincipal = UserPrincipal.builder()
                .id(101L)
                .email("billing_specialist@hyrrapp.com")
                .firstName("Billing")
                .lastName("Specialist")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_BILLING_SUPPORT_SPECIALIST")))
                .build();

        auditorPrincipal = UserPrincipal.builder()
                .id(202L)
                .email("support_auditor@hyrrapp.com")
                .firstName("Support")
                .lastName("Auditor")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();
    }

    @Test
    @DisplayName("Payment Failure Diagnosis: Declined card correctly classified as PAYMENT_METHOD_REJECTED")
    void testDiagnoseFailure_DeclinedCard() {
        PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                .id(501L)
                .transactionNo("TX-2026-0501")
                .status(TransactionStatus.FAILED)
                .failureCode("card_declined")
                .failureReason("Do not honor card 4111111111111111")
                .amount(new BigDecimal("150.00"))
                .currency("USD")
                .build();

        when(paymentTransactionRepository.findById(501L)).thenReturn(Optional.of(tx));

        PaymentFailureDiagnosisDto result = diagnosisService.diagnoseFailure(501L, specialistPrincipal);

        assertNotNull(result);
        assertEquals(501L, result.getTransactionId());
        assertEquals("PAYMENT_METHOD_REJECTED", result.getFailureClassification());
        assertFalse(result.isRetryEligible());
        assertNotNull(result.getRecommendations());
        assertFalse(result.getRecommendations().isEmpty());
    }

    @Test
    @DisplayName("Payment Failure Diagnosis: Insufficient funds requires customer action")
    void testDiagnoseFailure_InsufficientFunds() {
        PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                .id(502L)
                .transactionNo("TX-2026-0502")
                .status(TransactionStatus.FAILED)
                .failureCode("insufficient_funds")
                .failureReason("Account has insufficient funds to complete transaction")
                .amount(new BigDecimal("49.99"))
                .currency("USD")
                .build();

        when(paymentTransactionRepository.findById(502L)).thenReturn(Optional.of(tx));

        PaymentFailureDiagnosisDto result = diagnosisService.diagnoseFailure(502L, specialistPrincipal);

        assertNotNull(result);
        assertEquals("INSUFFICIENT_FUNDS", result.getFailureClassification());
        assertTrue(result.isRetryEligible());
    }

    @Test
    @DisplayName("Authoritative Status Verification: Flags INTERNAL_PENDING_EXTERNAL_SUCCESS when provider captured payment")
    void testVerifyTransactionStatus_DetectsDiscrepancy() {
        PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                .id(503L)
                .transactionNo("TX-2026-0503")
                .status(TransactionStatus.PENDING)
                .provider(PaymentProviderType.RAZORPAY)
                .providerOrderId("order_ABC123")
                .providerPaymentId("pay_XYZ789")
                .amount(new BigDecimal("99.00"))
                .currency("INR")
                .build();

        BillingWebhookEventEntity webhook = BillingWebhookEventEntity.builder()
                .id(1L)
                .eventId("evt_1001")
                .eventType("payment.captured")
                .provider(PaymentProviderType.RAZORPAY)
                .providerOrderId("order_ABC123")
                .providerPaymentId("pay_XYZ789")
                .status(WebhookProcessingStatus.PROCESSED)
                .createdAt(LocalDateTime.now())
                .build();

        when(paymentTransactionRepository.findById(503L)).thenReturn(Optional.of(tx));
        when(webhookEventRepository.findTop50ByOrderByCreatedAtDesc()).thenReturn(List.of(webhook));

        TransactionStatusVerificationDto result = verificationService.verifyTransactionStatus(503L, specialistPrincipal);

        assertNotNull(result);
        assertFalse(result.isStatusMatched());
        assertEquals("INTERNAL_PENDING_EXTERNAL_SUCCESS", result.getDiscrepancyType());
        assertNotNull(result.getRecommendedAction());
    }

    @Test
    @DisplayName("Auditor Zero-Mutation Guard: Auditor cannot trigger status verification")
    void testVerifyTransactionStatus_AuditorBlocked() {
        assertThrows(AccessDeniedException.class, () ->
                verificationService.verifyTransactionStatus(504L, auditorPrincipal));
    }

    @Test
    @DisplayName("Invoice Verification: Flags inconsistency when invoice is marked PAID but transaction is FAILED")
    void testVerifyInvoice_PaymentConsistency() {
        InvoiceEntity invoice = InvoiceEntity.builder()
                .id(301L)
                .invoiceNumber("INV-2026-0301")
                .status(InvoiceStatus.ISSUED)
                .paymentStatus("PAID")
                .totalAmount(new BigDecimal("100.00"))
                .transactionId(505L)
                .build();

        PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                .id(505L)
                .transactionNo("TX-2026-0505")
                .status(TransactionStatus.FAILED)
                .amount(new BigDecimal("100.00"))
                .build();

        when(invoiceRepository.findById(301L)).thenReturn(Optional.of(invoice));
        when(paymentTransactionRepository.findById(505L)).thenReturn(Optional.of(tx));

        InvoiceVerificationDto result = invoiceReceiptService.verifyInvoice(301L, specialistPrincipal);

        assertNotNull(result);
        assertFalse(result.isPaymentStatusConsistent());
        assertNotNull(result.getDiscrepancies());
        assertFalse(result.getDiscrepancies().isEmpty());
    }

    @Test
    @DisplayName("Receipt Issuance: Successfully issues receipt for confirmed SUCCEEDED transaction")
    void testIssueReceipt_Success() {
        PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                .id(506L)
                .transactionNo("TX-2026-0506")
                .status(TransactionStatus.SUCCEEDED)
                .amount(new BigDecimal("250.00"))
                .currency("USD")
                .customerId(99L)
                .customerName("Jane Doe")
                .customerEmail("jane.doe@example.com")
                .provider(PaymentProviderType.STRIPE)
                .providerPaymentId("ch_stripe_999")
                .build();

        when(paymentTransactionRepository.findById(506L)).thenReturn(Optional.of(tx));
        when(receiptRepository.findByTransactionId(506L)).thenReturn(Optional.empty());
        when(receiptRepository.count()).thenReturn(10L);
        when(receiptRepository.save(any(BillingPaymentReceiptEntity.class))).thenAnswer(invocation -> {
            BillingPaymentReceiptEntity entity = invocation.getArgument(0);
            entity.setId(11L);
            return entity;
        });

        IssuePaymentReceiptRequest request = IssuePaymentReceiptRequest.builder()
                .transactionId(506L)
                .notes("Standard receipt issuance")
                .build();

        ReceiptVerificationDto result = invoiceReceiptService.issueOrRegenerateReceipt(request, specialistPrincipal);

        assertNotNull(result);
        assertEquals(506L, result.getTransactionId());
        assertEquals("ISSUED", result.getStatus());
        assertTrue(result.isAmountConsistent());
        assertNotNull(result.getReceiptNumber());
        assertTrue(result.getReceiptNumber().startsWith("RCPT-"));
    }

    @Test
    @DisplayName("Receipt Issuance: Blocked with BadRequestException for non-succeeded transactions")
    void testIssueReceipt_BlockedForFailedTransaction() {
        PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                .id(507L)
                .transactionNo("TX-2026-0507")
                .status(TransactionStatus.FAILED)
                .amount(new BigDecimal("50.00"))
                .build();

        when(paymentTransactionRepository.findById(507L)).thenReturn(Optional.of(tx));

        IssuePaymentReceiptRequest request = IssuePaymentReceiptRequest.builder()
                .transactionId(507L)
                .build();

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                invoiceReceiptService.issueOrRegenerateReceipt(request, specialistPrincipal));

        assertTrue(ex.getMessage().contains("Receipt cannot be issued for non-succeeded transaction"));
    }

    @Test
    @DisplayName("Investigation Lifecycle: Creates investigation with reference, initial note, and audit event")
    void testCreateInvestigation_Success() {
        PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                .id(508L)
                .transactionNo("TX-2026-0508")
                .status(TransactionStatus.FAILED)
                .failureCode("card_declined")
                .failureReason("Declined")
                .amount(new BigDecimal("199.00"))
                .build();

        when(paymentTransactionRepository.findById(508L)).thenReturn(Optional.of(tx));
        when(investigationRepository.count()).thenReturn(5L);
        when(investigationRepository.save(any(SupportTransactionInvestigationEntity.class))).thenAnswer(invocation -> {
            SupportTransactionInvestigationEntity entity = invocation.getArgument(0);
            entity.setId(6L);
            return entity;
        });

        CreateTransactionInvestigationRequest request = CreateTransactionInvestigationRequest.builder()
                .transactionId(508L)
                .category("PAYMENT_FAILURE_DIAGNOSIS")
                .priority("HIGH")
                .suspectedDiscrepancy("INTERNAL_PENDING_EXTERNAL_SUCCESS")
                .initialNotes("Customer reported payment went through on banking app.")
                .build();

        TransactionInvestigationResponse result = investigationService.createInvestigation(request, specialistPrincipal);

        assertNotNull(result);
        assertEquals(6L, result.getId());
        assertEquals("OPEN", result.getStatus());
        assertEquals("HIGH", result.getPriority());
        assertTrue(result.getInvestigationReference().startsWith("TINV-"));

        verify(noteRepository, times(1)).save(any(SupportTransactionInvestigationNoteEntity.class));
        verify(eventRepository, times(1)).save(any(SupportTransactionInvestigationEventEntity.class));
    }

    @Test
    @DisplayName("Auditor Zero-Mutation Guard: Auditor cannot create an investigation")
    void testCreateInvestigation_AuditorBlocked() {
        CreateTransactionInvestigationRequest request = CreateTransactionInvestigationRequest.builder()
                .transactionId(509L)
                .category("PAYMENT_FAILURE_DIAGNOSIS")
                .build();

        assertThrows(AccessDeniedException.class, () ->
                investigationService.createInvestigation(request, auditorPrincipal));
    }

    @Test
    @DisplayName("Duplicate Detection: Flags candidates with matching provider payment ID or within 24h window")
    void testFindDuplicateCandidates_MatchesWithinWindow() {
        LocalDateTime now = LocalDateTime.now();

        PaymentTransactionEntity target = PaymentTransactionEntity.builder()
                .id(510L)
                .transactionNo("TX-2026-0510")
                .customerId(44L)
                .customerType(PlanAudience.INDIVIDUAL_USER)
                .amount(new BigDecimal("75.00"))
                .currency("USD")
                .status(TransactionStatus.FAILED)
                .providerPaymentId("pay_dup_001")
                .createdAt(now)
                .build();

        PaymentTransactionEntity matchByProvider = PaymentTransactionEntity.builder()
                .id(511L)
                .transactionNo("TX-2026-0511")
                .customerId(44L)
                .customerType(PlanAudience.INDIVIDUAL_USER)
                .amount(new BigDecimal("75.00"))
                .currency("USD")
                .status(TransactionStatus.SUCCEEDED)
                .providerPaymentId("pay_dup_001")
                .createdAt(now.minusHours(1))
                .build();

        PaymentTransactionEntity matchByWindow = PaymentTransactionEntity.builder()
                .id(512L)
                .transactionNo("TX-2026-0512")
                .customerId(44L)
                .customerType(PlanAudience.INDIVIDUAL_USER)
                .amount(new BigDecimal("75.00"))
                .currency("USD")
                .status(TransactionStatus.PENDING)
                .providerPaymentId("pay_other_002")
                .createdAt(now.minusHours(3))
                .build();

        when(paymentTransactionRepository.findById(510L)).thenReturn(Optional.of(target));
        when(paymentTransactionRepository.findByProviderPaymentIdOrderByCreatedAtDesc("pay_dup_001"))
                .thenReturn(List.of(target, matchByProvider));
        when(paymentTransactionRepository.findByCustomerIdAndCustomerType(44L, PlanAudience.INDIVIDUAL_USER))
                .thenReturn(List.of(target, matchByProvider, matchByWindow));

        List<DuplicateTransactionCandidateDto> candidates = investigationService.findDuplicateCandidates(510L, specialistPrincipal);

        assertNotNull(candidates);
        assertEquals(2, candidates.size());
        assertTrue(candidates.stream().anyMatch(c -> "MATCHING_PROVIDER_PAYMENT_ID".equals(c.getSimilarityReason())));
        assertTrue(candidates.stream().anyMatch(c -> "REPEATED_ATTEMPT_WITHIN_WINDOW".equals(c.getSimilarityReason())));
    }
}

