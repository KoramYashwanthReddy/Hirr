package com.hyrrapp.common.financial;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.financial.dto.*;
import com.hyrrapp.common.financial.entity.*;
import com.hyrrapp.common.financial.repository.*;
import com.hyrrapp.common.financial.service.impl.FinancialTransactionServiceImpl;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class Module128FinancialIntegrityTest {
    private static final String WEBHOOK_TEST_SECRET = "financial-webhook-test-secret-32-bytes";

    @Mock
    private FinancialTransactionRepository transactionRepository;

    @Mock
    private FinancialIdempotencyKeyRepository idempotencyKeyRepository;

    @Mock
    private FinancialWebhookEventRepository webhookEventRepository;

    @Mock
    private FinancialRefundOperationRepository refundRepository;

    @Mock
    private FinancialAdjustmentRepository adjustmentRepository;

    @Mock
    private FinancialReconciliationRunRepository reconciliationRunRepository;

    @Mock
    private FinancialReconciliationRecordRepository reconciliationRecordRepository;

    @Mock
    private FinancialAuditLedgerRepository auditLedgerRepository;

    private FinancialTransactionServiceImpl financialService;
    private ObjectMapper objectMapper;

    private UserPrincipal adminPrincipal;
    private UserPrincipal auditorPrincipal;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        financialService = new FinancialTransactionServiceImpl(
                transactionRepository,
                idempotencyKeyRepository,
                webhookEventRepository,
                refundRepository,
                adjustmentRepository,
                reconciliationRunRepository,
                reconciliationRecordRepository,
                auditLedgerRepository,
                objectMapper
        );
        ReflectionTestUtils.setField(financialService, "webhookSecret", WEBHOOK_TEST_SECRET);

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("fin_admin@hyrrapp.io")
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        auditorPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("support_auditor@hyrrapp.io")
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();
    }

    @Test
    @DisplayName("Scenario 01: getCatalog returns Module 128 metadata and exact precision invariants")
    void test01_getCatalog_returnsModule128AndGovernanceInvariants() {
        FinancialCatalogDto catalog = financialService.getCatalog();
        assertNotNull(catalog);
        assertEquals(26, catalog.getPhase());
        assertEquals("MODULE-128", catalog.getModule().getCode());
        assertNotNull(catalog.getGovernance().getInvariants());
        assertEquals(8, catalog.getGovernance().getInvariants().size());
    }

    @Test
    @DisplayName("Scenario 02: getSummary aggregates settled volumes, counts, and discrepancies")
    void test02_getSummary_aggregatesFinancialMetricsAndDiscrepancies() {
        FinancialTransactionEntity tx1 = FinancialTransactionEntity.builder()
                .id(1L)
                .transactionReference("FTX-001")
                .amount(new BigDecimal("9999.0000"))
                .status("CAPTURED")
                .reconciliationStatus("MATCHED")
                .refundedAmount(BigDecimal.ZERO)
                .companyId(10L)
                .build();

        FinancialTransactionEntity tx2 = FinancialTransactionEntity.builder()
                .id(2L)
                .transactionReference("FTX-002")
                .amount(new BigDecimal("2999.0000"))
                .status("PENDING")
                .reconciliationStatus("PENDING")
                .refundedAmount(BigDecimal.ZERO)
                .companyId(10L)
                .build();

        when(transactionRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(tx1, tx2));
        when(reconciliationRecordRepository.count()).thenReturn(1L);
        when(reconciliationRecordRepository.countByResolutionStatus("OPEN")).thenReturn(1L);
        when(reconciliationRecordRepository.countByResolutionStatus("RESOLVED")).thenReturn(0L);

        FinancialSummaryDto summary = financialService.getSummary(adminPrincipal);
        assertNotNull(summary);
        assertEquals(2, summary.getTotalTransactions());
        assertEquals(1, summary.getCapturedCount());
        assertEquals(1, summary.getPendingCount());
        assertEquals(new BigDecimal("9999.0000"), summary.getTotalSettledVolume());
        assertEquals(1L, summary.getTotalDiscrepancies());
    }

    @Test
    @DisplayName("Scenario 03: initiatePayment with authoritative pricing derives correct amount")
    void test03_initiatePayment_withAuthoritativePricing_succeeds() {
        InitiatePaymentRequest request = InitiatePaymentRequest.builder()
                .businessOperationId("OP-100")
                .planCode("ENTERPRISE")
                .idempotencyKey("idem_key_001")
                .currency("INR")
                .build();

        when(idempotencyKeyRepository.findByIdempotencyKeyAndScope(any(), any())).thenReturn(Optional.empty());
        when(transactionRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        FinancialTransactionDto result = financialService.initiatePayment(request, adminPrincipal);
        assertNotNull(result);
        assertEquals(new BigDecimal("9999.0000"), result.getAmount());
        assertEquals("CREATED", result.getStatus());
        assertEquals("RAZORPAY", result.getProvider());
    }

    @Test
    @DisplayName("Scenario 04: initiatePayment with tampered price throws SecurityException")
    void test04_initiatePayment_withTamperedAmount_throwsSecurityException() {
        InitiatePaymentRequest request = InitiatePaymentRequest.builder()
                .businessOperationId("OP-TAMPER")
                .planCode("ENTERPRISE")
                .amount(new BigDecimal("1.0000")) // Client attempts to override ₹9999 to ₹1
                .idempotencyKey("idem_key_tamper")
                .currency("INR")
                .build();

        when(idempotencyKeyRepository.findByIdempotencyKeyAndScope(any(), any())).thenReturn(Optional.empty());

        SecurityException ex = assertThrows(SecurityException.class, () ->
                financialService.initiatePayment(request, adminPrincipal));
        assertTrue(ex.getMessage().contains("Authoritative pricing check failed"));
    }

    @Test
    @DisplayName("Scenario 05: initiatePayment with identical idempotency key returns cached response")
    void test05_initiatePayment_idempotentReplay_returnsCachedPayload() throws Exception {
        InitiatePaymentRequest request = InitiatePaymentRequest.builder()
                .businessOperationId("OP-REPLAY")
                .planCode("STARTER")
                .idempotencyKey("idem_key_replay")
                .currency("INR")
                .build();

        String payloadJson = objectMapper.writeValueAsString(request);
        String sha256 = calculateHash(payloadJson);

        FinancialTransactionDto cachedDto = FinancialTransactionDto.builder()
                .transactionReference("FTX-CACHED-01")
                .businessOperationId("OP-REPLAY")
                .amount(new BigDecimal("999.0000"))
                .status("CREATED")
                .build();

        FinancialIdempotencyKeyEntity cachedKey = FinancialIdempotencyKeyEntity.builder()
                .idempotencyKey("idem_key_replay")
                .scope("FINANCIAL_PAYMENT_INIT")
                .requestHash(sha256)
                .status("COMPLETED")
                .responsePayloadJson(objectMapper.writeValueAsString(cachedDto))
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();

        when(idempotencyKeyRepository.findByIdempotencyKeyAndScope("idem_key_replay", "FINANCIAL_PAYMENT_INIT"))
                .thenReturn(Optional.of(cachedKey));

        FinancialTransactionDto result = financialService.initiatePayment(request, adminPrincipal);
        assertNotNull(result);
        assertEquals("FTX-CACHED-01", result.getTransactionReference());
        verify(transactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("Scenario 06: initiatePayment with IN_FLIGHT idempotency key throws concurrent transaction exception")
    void test06_initiatePayment_inFlightDuplicate_throwsConcurrentTransactionException() {
        InitiatePaymentRequest request = InitiatePaymentRequest.builder()
                .businessOperationId("OP-CONCURRENT")
                .planCode("STARTER")
                .idempotencyKey("idem_in_flight")
                .currency("INR")
                .build();

        FinancialIdempotencyKeyEntity inFlight = FinancialIdempotencyKeyEntity.builder()
                .idempotencyKey("idem_in_flight")
                .scope("FINANCIAL_PAYMENT_INIT")
                .requestHash("somehash")
                .status("IN_FLIGHT")
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();

        when(idempotencyKeyRepository.findByIdempotencyKeyAndScope("idem_in_flight", "FINANCIAL_PAYMENT_INIT"))
                .thenReturn(Optional.of(inFlight));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                financialService.initiatePayment(request, adminPrincipal));
        assertTrue(ex.getMessage().contains("Concurrent transaction in progress"));
    }

    @Test
    @DisplayName("Scenario 07: initiatePayment with key reused for different payload throws IllegalArgumentException")
    void test07_initiatePayment_conflictingPayload_throwsIllegalArgumentException() {
        InitiatePaymentRequest request = InitiatePaymentRequest.builder()
                .businessOperationId("OP-CONFLICT")
                .planCode("STARTER")
                .idempotencyKey("idem_reused_key")
                .currency("INR")
                .build();

        FinancialIdempotencyKeyEntity completedKey = FinancialIdempotencyKeyEntity.builder()
                .idempotencyKey("idem_reused_key")
                .scope("FINANCIAL_PAYMENT_INIT")
                .requestHash("different_hash_from_earlier_payload")
                .status("COMPLETED")
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();

        when(idempotencyKeyRepository.findByIdempotencyKeyAndScope("idem_reused_key", "FINANCIAL_PAYMENT_INIT"))
                .thenReturn(Optional.of(completedKey));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                financialService.initiatePayment(request, adminPrincipal));
        assertTrue(ex.getMessage().contains("Idempotency key reused with different request payload"));
    }

    @Test
    @DisplayName("Scenario 08: updateTransactionStatus with valid state transition updates entity and records audit entry")
    void test08_updateTransactionStatus_validTransition_updatesAndAudits() {
        FinancialTransactionEntity entity = FinancialTransactionEntity.builder()
                .id(1L)
                .transactionReference("FTX-VALID")
                .amount(new BigDecimal("9999.0000"))
                .currency("INR")
                .status("CREATED")
                .companyId(10L)
                .build();

        when(transactionRepository.findByTransactionReference("FTX-VALID")).thenReturn(Optional.of(entity));
        when(transactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        UpdateTransactionStatusRequest req = UpdateTransactionStatusRequest.builder()
                .status("INITIATED")
                .build();

        FinancialTransactionDto dto = financialService.updateTransactionStatus("FTX-VALID", req, adminPrincipal);
        assertEquals("INITIATED", dto.getStatus());
        verify(auditLedgerRepository).save(any());
    }

    @Test
    @DisplayName("Scenario 09: updateTransactionStatus with illegal jump throws IllegalStateException")
    void test09_updateTransactionStatus_illegalTransition_throwsIllegalStateException() {
        FinancialTransactionEntity entity = FinancialTransactionEntity.builder()
                .id(1L)
                .transactionReference("FTX-ILLEGAL")
                .amount(new BigDecimal("9999.0000"))
                .currency("INR")
                .status("CREATED")
                .companyId(10L)
                .build();

        when(transactionRepository.findByTransactionReference("FTX-ILLEGAL")).thenReturn(Optional.of(entity));

        UpdateTransactionStatusRequest req = UpdateTransactionStatusRequest.builder()
                .status("REFUNDED") // Illegal jump: CREATED -> REFUNDED
                .build();

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                financialService.updateTransactionStatus("FTX-ILLEGAL", req, adminPrincipal));
        assertTrue(ex.getMessage().contains("Illegal state transition"));
    }

    @Test
    @DisplayName("Scenario 10: updateTransactionStatus to CAPTURED synchronizes entitlement and completion timestamp")
    void test10_updateTransactionStatus_captured_synchronizesEntitlement() {
        FinancialTransactionEntity entity = FinancialTransactionEntity.builder()
                .id(1L)
                .transactionReference("FTX-CAPTURED")
                .subscriptionReference("SUB-999")
                .amount(new BigDecimal("9999.0000"))
                .currency("INR")
                .status("AUTHORIZED")
                .entitlementApplied(false)
                .companyId(10L)
                .build();

        when(transactionRepository.findByTransactionReference("FTX-CAPTURED")).thenReturn(Optional.of(entity));
        when(transactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        UpdateTransactionStatusRequest req = UpdateTransactionStatusRequest.builder()
                .status("CAPTURED")
                .providerPaymentId("pay_123456")
                .build();

        FinancialTransactionDto dto = financialService.updateTransactionStatus("FTX-CAPTURED", req, adminPrincipal);
        assertEquals("CAPTURED", dto.getStatus());
        assertTrue(dto.getEntitlementApplied());
        assertNotNull(dto.getCompletedAt());
    }

    @Test
    @DisplayName("Scenario 11: processWebhookEvent with valid signature transitions transaction to CAPTURED")
    void test11_processWebhook_validSignature_updatesTransaction() {
        FinancialTransactionEntity entity = FinancialTransactionEntity.builder()
                .id(1L)
                .transactionReference("FTX-WH-01")
                .amount(new BigDecimal("9999.0000"))
                .currency("INR")
                .status("INITIATED")
                .entitlementApplied(false)
                .build();

        when(webhookEventRepository.findByProviderEventId("evt_001")).thenReturn(Optional.empty());
        when(transactionRepository.lockForWebhookByReference("FTX-WH-01")).thenReturn(Optional.of(entity));
        when(transactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        String payload = "{\"event_id\":\"evt_001\",\"event_type\":\"payment.captured\",\"transaction_reference\":\"FTX-WH-01\",\"payment_id\":\"pay_wh_123\"}";
        ProcessWebhookRequest req = ProcessWebhookRequest.builder()
                .provider("RAZORPAY")
                .providerEventId("evt_001")
                .eventType("payment.captured")
                .signature(sign(payload))
                .payload(payload)
                .build();

        Map<String, Object> resp = financialService.processWebhookEvent(req, adminPrincipal);
        assertEquals("PROCESSED", resp.get("status"));
        assertEquals("CAPTURED", entity.getStatus());
        assertTrue(entity.getEntitlementApplied());
    }

    @Test
    @DisplayName("Scenario 12: processWebhookEvent with invalid signature is denied")
    void test12_processWebhook_invalidSignature_throwsSecurityException() {
        ProcessWebhookRequest req = ProcessWebhookRequest.builder()
                .provider("RAZORPAY")
                .providerEventId("evt_tampered")
                .eventType("payment.captured")
                .signature("invalid_hmac_signature")
                .payload("{\"transaction_reference\":\"FTX-WH-02\"}")
                .build();

        when(webhookEventRepository.findByProviderEventId("evt_tampered")).thenReturn(Optional.empty());

        AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                financialService.processWebhookEvent(req, adminPrincipal));
        assertTrue(ex.getMessage().contains("Webhook signature verification failed"));
    }

    @Test
    @DisplayName("Scenario 13: processWebhookEvent with duplicate event ID is ignored idempotently")
    void test13_processWebhook_duplicateEvent_isIgnored() {
        FinancialWebhookEventEntity existingEvent = FinancialWebhookEventEntity.builder()
                .providerEventId("evt_dup")
                .processingStatus("PROCESSED")
                .build();

        when(webhookEventRepository.findByProviderEventId("evt_dup")).thenReturn(Optional.of(existingEvent));

        String payload = "{\"event_id\":\"evt_dup\",\"event_type\":\"payment.captured\",\"transaction_reference\":\"FTX-DUP\"}";
        existingEvent.setPayloadJson(payload);
        existingEvent.setEventType("payment.captured");
        ProcessWebhookRequest req = ProcessWebhookRequest.builder()
                .provider("RAZORPAY")
                .providerEventId("evt_dup")
                .eventType("payment.captured")
                .signature(sign(payload))
                .payload(payload)
                .build();

        Map<String, Object> resp = financialService.processWebhookEvent(req, adminPrincipal);
        assertEquals("DUPLICATE_IGNORED", resp.get("status"));
        verify(webhookEventRepository, never()).save(any());
    }

    @Test
    void webhookRejectsFormerTestSignatureBypass() {
        String payload = "{\"event_id\":\"evt_forged\",\"event_type\":\"payment.captured\",\"transaction_reference\":\"FTX-WH-01\"}";
        ProcessWebhookRequest request = ProcessWebhookRequest.builder().provider("RAZORPAY")
                .providerEventId("evt_forged").eventType("payment.captured")
                .signature("test_signature_valid_abc123").payload(payload).build();
        assertThrows(AccessDeniedException.class, () -> financialService.processWebhookEvent(request, adminPrincipal));
        verifyNoInteractions(transactionRepository, webhookEventRepository);
    }

    @Test
    void webhookRejectsNonFinancePrincipalBeforeReadingEvent() {
        ProcessWebhookRequest request = ProcessWebhookRequest.builder().provider("RAZORPAY")
                .providerEventId("evt_001").eventType("payment.captured")
                .signature("anything").payload("{}").build();
        assertThrows(AccessDeniedException.class, () -> financialService.processWebhookEvent(request, auditorPrincipal));
        assertThrows(AccessDeniedException.class, () -> financialService.processWebhookEvent(request, null));
        verifyNoInteractions(transactionRepository, webhookEventRepository);
    }

    @Test
    void webhookRejectsUnsignedEventMetadataChanges() {
        String payload = "{\"event_id\":\"evt_original\",\"event_type\":\"payment.authorized\",\"transaction_reference\":\"FTX-WH-01\"}";
        ProcessWebhookRequest request = ProcessWebhookRequest.builder().provider("RAZORPAY")
                .providerEventId("evt_changed").eventType("payment.captured")
                .signature(sign(payload)).payload(payload).build();
        assertThrows(AccessDeniedException.class, () -> financialService.processWebhookEvent(request, adminPrincipal));
        verifyNoInteractions(transactionRepository);
    }

    @Test
    void webhookFailsClosedWithoutConfiguredSecret() {
        ReflectionTestUtils.setField(financialService, "webhookSecret", "");
        ProcessWebhookRequest request = ProcessWebhookRequest.builder().provider("RAZORPAY")
                .providerEventId("evt_001").eventType("payment.captured")
                .signature("anything").payload("{}").build();
        assertThrows(IllegalStateException.class, () -> financialService.processWebhookEvent(request, adminPrincipal));
        verifyNoInteractions(transactionRepository, webhookEventRepository);
    }

    @Test
    void webhookRejectsIdentifiersPointingToDifferentTransactions() {
        String payload = "{\"event_id\":\"evt_conflict\",\"event_type\":\"payment.captured\",\"transaction_reference\":\"FTX-A\",\"payment_id\":\"pay_B\"}";
        ProcessWebhookRequest request = ProcessWebhookRequest.builder().provider("RAZORPAY")
                .providerEventId("evt_conflict").eventType("payment.captured")
                .signature(sign(payload)).payload(payload).build();
        when(transactionRepository.lockForWebhookByReference("FTX-A"))
                .thenReturn(Optional.of(FinancialTransactionEntity.builder().id(1L).transactionReference("FTX-A").build()));
        when(transactionRepository.lockForWebhookByPaymentId("pay_B"))
                .thenReturn(Optional.of(FinancialTransactionEntity.builder().id(2L).providerPaymentId("pay_B").build()));

        assertThrows(AccessDeniedException.class, () -> financialService.processWebhookEvent(request, adminPrincipal));
        verify(transactionRepository, never()).save(any());
        verify(webhookEventRepository, never()).save(any());
    }

    @Test
    void webhookRecordsOutOfOrderEventWithoutChangingCapturedTransaction() {
        String payload = "{\"event_id\":\"evt_old\",\"event_type\":\"payment.authorized\",\"transaction_reference\":\"FTX-CAPTURED\"}";
        ProcessWebhookRequest request = ProcessWebhookRequest.builder().provider("RAZORPAY")
                .providerEventId("evt_old").eventType("payment.authorized")
                .signature(sign(payload)).payload(payload).build();
        FinancialTransactionEntity transaction = FinancialTransactionEntity.builder().id(1L)
                .transactionReference("FTX-CAPTURED").status("CAPTURED").entitlementApplied(true).build();
        when(transactionRepository.lockForWebhookByReference("FTX-CAPTURED"))
                .thenReturn(Optional.of(transaction));

        Map<String, Object> result = financialService.processWebhookEvent(request, adminPrincipal);
        assertEquals("OUT_OF_ORDER_IGNORED", result.get("status"));
        assertEquals("CAPTURED", transaction.getStatus());
        verify(transactionRepository, never()).save(any());
        verify(webhookEventRepository).save(argThat(event ->
                "OUT_OF_ORDER_IGNORED".equals(event.getProcessingStatus())));
    }

    @Test
    void webhookCannotBypassRefundAmountWorkflow() {
        String payload = "{\"event_id\":\"evt_refund\",\"event_type\":\"refund.processed\",\"transaction_reference\":\"FTX-CAPTURED\"}";
        ProcessWebhookRequest request = ProcessWebhookRequest.builder().provider("RAZORPAY")
                .providerEventId("evt_refund").eventType("refund.processed")
                .signature(sign(payload)).payload(payload).build();

        assertThrows(IllegalArgumentException.class, () -> financialService.processWebhookEvent(request, adminPrincipal));
        verifyNoInteractions(transactionRepository, webhookEventRepository);
    }

    @Test
    void webhookAcceptsProviderSignedPaymentEnvelopeAndChecksAmount() {
        String payload = "{\"id\":\"evt_provider\",\"event\":\"payment.captured\","
                + "\"payload\":{\"payment\":{\"entity\":{\"id\":\"pay_provider\","
                + "\"order_id\":\"order_provider\",\"amount\":99900,\"currency\":\"INR\"}}}}";
        ProcessWebhookRequest request = ProcessWebhookRequest.builder().provider("RAZORPAY")
                .providerEventId("evt_provider").eventType("payment.captured")
                .signature(sign(payload)).payload(payload).build();
        FinancialTransactionEntity transaction = FinancialTransactionEntity.builder().id(1L)
                .transactionReference("FTX-PROVIDER").providerOrderId("order_provider")
                .amount(new BigDecimal("999.0000")).currency("INR")
                .status("INITIATED").build();
        when(transactionRepository.lockForWebhookByOrderId("order_provider")).thenReturn(Optional.of(transaction));

        assertEquals("PROCESSED", financialService.processWebhookEvent(request, adminPrincipal).get("status"));
        assertEquals("CAPTURED", transaction.getStatus());
        assertEquals("pay_provider", transaction.getProviderPaymentId());
    }

    @Test
    void webhookRejectsProviderAmountMismatch() {
        String payload = "{\"id\":\"evt_amount\",\"event\":\"payment.captured\","
                + "\"payload\":{\"payment\":{\"entity\":{\"id\":\"pay_amount\","
                + "\"order_id\":\"order_amount\",\"amount\":100,\"currency\":\"INR\"}}}}";
        ProcessWebhookRequest request = ProcessWebhookRequest.builder().provider("RAZORPAY")
                .providerEventId("evt_amount").eventType("payment.captured")
                .signature(sign(payload)).payload(payload).build();
        FinancialTransactionEntity transaction = FinancialTransactionEntity.builder().id(1L)
                .transactionReference("FTX-AMOUNT").providerOrderId("order_amount")
                .amount(new BigDecimal("999.0000")).currency("INR")
                .status("INITIATED").build();
        when(transactionRepository.lockForWebhookByOrderId("order_amount")).thenReturn(Optional.of(transaction));

        assertThrows(AccessDeniedException.class, () -> financialService.processWebhookEvent(request, adminPrincipal));
        verify(transactionRepository, never()).save(any());
        verify(webhookEventRepository, never()).save(any());
    }

    @Test
    void webhookRechecksDuplicateAfterTransactionLock() {
        String payload = "{\"event_id\":\"evt_race\",\"event_type\":\"payment.captured\","
                + "\"transaction_reference\":\"FTX-RACE\"}";
        ProcessWebhookRequest request = ProcessWebhookRequest.builder().provider("RAZORPAY")
                .providerEventId("evt_race").eventType("payment.captured")
                .signature(sign(payload)).payload(payload).build();
        FinancialWebhookEventEntity existing = FinancialWebhookEventEntity.builder()
                .providerEventId("evt_race").eventType("payment.captured")
                .payloadJson(payload).processingStatus("PROCESSED").build();
        when(webhookEventRepository.findByProviderEventId("evt_race"))
                .thenReturn(Optional.empty(), Optional.of(existing));
        when(transactionRepository.lockForWebhookByReference("FTX-RACE"))
                .thenReturn(Optional.of(FinancialTransactionEntity.builder().id(1L).build()));

        assertEquals("DUPLICATE_IGNORED", financialService.processWebhookEvent(request, adminPrincipal).get("status"));
        verify(transactionRepository, never()).save(any());
        verify(webhookEventRepository, never()).save(any());
    }

    private static String sign(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(WEBHOOK_TEST_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new AssertionError(ex);
        }
    }

    @Test
    @DisplayName("Scenario 14: requestRefund and approveRefund safely update balances and transaction state")
    void test14_requestAndApproveRefund_validBalance_updatesRefundedAmount() {
        FinancialTransactionEntity entity = FinancialTransactionEntity.builder()
                .id(1L)
                .transactionReference("FTX-REFUND-01")
                .amount(new BigDecimal("9999.0000"))
                .refundedAmount(BigDecimal.ZERO)
                .currency("INR")
                .status("CAPTURED")
                .companyId(10L)
                .build();

        FinancialRefundOperationEntity refundEntity = FinancialRefundOperationEntity.builder()
                .id(1L)
                .refundReference("REF-001")
                .transactionReference("FTX-REFUND-01")
                .requestedAmount(new BigDecimal("5000.0000"))
                .currency("INR")
                .reason("Partial refund")
                .status("REQUESTED")
                .build();

        when(transactionRepository.findByTransactionReference("FTX-REFUND-01")).thenReturn(Optional.of(entity));
        when(refundRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(refundRepository.findByRefundReference("REF-001")).thenReturn(Optional.of(refundEntity));
        when(transactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // Step 1: Request refund
        RequestRefundRequest req = RequestRefundRequest.builder()
                .amount(new BigDecimal("5000.0000"))
                .reason("Partial refund")
                .idempotencyKey("idem_ref_1")
                .build();

        FinancialRefundOperationDto refDto = financialService.requestRefund("FTX-REFUND-01", req, adminPrincipal);
        assertEquals("REQUESTED", refDto.getStatus());
        assertEquals("REFUND_PENDING", entity.getStatus());

        // Step 2: Approve refund
        ApproveRefundRequest approveReq = ApproveRefundRequest.builder()
                .providerRefundId("rfnd_prov_123")
                .build();

        FinancialRefundOperationDto approvedDto = financialService.approveRefund("FTX-REFUND-01", "REF-001", approveReq, adminPrincipal);
        assertEquals("COMPLETED", approvedDto.getStatus());
        assertEquals(new BigDecimal("5000.0000"), entity.getRefundedAmount());
        assertEquals("PARTIALLY_REFUNDED", entity.getStatus());
    }

    @Test
    @DisplayName("Scenario 15: requestRefund exceeding available balance throws IllegalArgumentException")
    void test15_requestRefund_exceedingBalance_throwsIllegalArgumentException() {
        FinancialTransactionEntity entity = FinancialTransactionEntity.builder()
                .id(1L)
                .transactionReference("FTX-EXCEED")
                .amount(new BigDecimal("9999.0000"))
                .refundedAmount(new BigDecimal("9000.0000"))
                .currency("INR")
                .status("PARTIALLY_REFUNDED")
                .companyId(10L)
                .build();

        when(transactionRepository.findByTransactionReference("FTX-EXCEED")).thenReturn(Optional.of(entity));

        RequestRefundRequest req = RequestRefundRequest.builder()
                .amount(new BigDecimal("1500.0000")) // Remaining balance is 999.0000
                .reason("Too much")
                .idempotencyKey("idem_ref_exceed")
                .build();

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                financialService.requestRefund("FTX-EXCEED", req, adminPrincipal));
        assertTrue(ex.getMessage().contains("exceeds remaining refundable balance"));
    }

    @Test
    @DisplayName("Scenario 16: triggerReconciliation detects discrepancies and Auditor Zero-Mutation Guard blocks auditor mutation")
    void test16_reconciliationAndDiscrepancyResolution_withAuditorZeroMutationGuard() {
        FinancialTransactionEntity entity = FinancialTransactionEntity.builder()
                .id(1L)
                .transactionReference("FTX-REC-DISC")
                .amount(new BigDecimal("9999.0000"))
                .currency("INR")
                .status("CAPTURED")
                .reconciliationStatus("PENDING")
                .build();

        when(transactionRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(entity));
        when(reconciliationRunRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // Provider item with mismatched amount (₹9000 vs ₹9999)
        TriggerReconciliationRequest.ProviderTransactionItem item = TriggerReconciliationRequest.ProviderTransactionItem.builder()
                .transactionReference("FTX-REC-DISC")
                .amount(new BigDecimal("9000.0000"))
                .currency("INR")
                .status("CAPTURED")
                .build();

        TriggerReconciliationRequest req = TriggerReconciliationRequest.builder()
                .provider("RAZORPAY")
                .providerItems(List.of(item))
                .build();

        FinancialReconciliationRunDto run = financialService.triggerReconciliation(req, adminPrincipal);
        assertNotNull(run);
        assertEquals(1, run.getDiscrepancyCount());
        assertEquals("AMOUNT_MISMATCH", entity.getReconciliationStatus());

        // Auditor Zero-Mutation Guard check
        AccessDeniedException denied = assertThrows(AccessDeniedException.class, () ->
                financialService.triggerReconciliation(req, auditorPrincipal));
        assertTrue(denied.getMessage().contains("Auditor Zero-Mutation Guard"));
    }

    private String calculateHash(String data) {
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(data.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception e) {
            return "hash_fallback";
        }
    }
}
