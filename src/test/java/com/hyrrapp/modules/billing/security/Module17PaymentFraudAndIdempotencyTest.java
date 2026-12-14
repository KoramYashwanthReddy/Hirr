package com.hyrrapp.modules.billing.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.checkout.CheckoutSessionEntity;
import com.hyrrapp.modules.billing.checkout.CheckoutSessionRepository;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.idempotency.*;
import com.hyrrapp.modules.billing.payment.*;
import com.hyrrapp.modules.billing.refund.*;
import com.hyrrapp.modules.billing.refund.dto.RefundEligibilityResponseDto;
import com.hyrrapp.modules.billing.refund.dto.RefundRequestDto;
import com.hyrrapp.modules.billing.refund.dto.RefundResponseDto;
import com.hyrrapp.modules.billing.domain.service.BillingScheduleCalculator;
import com.hyrrapp.modules.billing.renewal.*;
import com.hyrrapp.modules.billing.service.BillingNotificationService;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.verification.*;
import com.hyrrapp.modules.billing.service.RazorpayHelperService;
import com.hyrrapp.modules.billing.service.SuperAdminBillingService;
import com.hyrrapp.modules.billing.webhook.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 17 Test Suite: Payment Fraud Prevention, Replay Protection & Idempotency.
 * Verifies:
 * 1. Centralized PostgreSQL Idempotency Engine (Payload Fingerprinting, Cache Hits, Conflict Detection, Fencing Tokens).
 * 2. Cryptographic Payment Verification (Constant-Time HMAC, Fail-Closed on Missing Secret, Tampering/Hijacking/Order/Amount/Currency Defenses).
 * 3. Webhook Ingestion & Replay Protection (Signature verification, SHA-256 deduplication, Out-of-order rejection).
 * 4. Refund Protection & Concurrent Balance Integrity (Row-level lock, Over-refund rejection, Timeout reconciliation).
 * 5. Subscription Activation Guard & Renewal Uniqueness (Zero unverified activations, Deduplicated renewal occurrences).
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 17: Payment Fraud Prevention, Replay Protection & Idempotency")
public class Module17PaymentFraudAndIdempotencyTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    // =========================================================================
    // 1. IDEMPOTENCY ENGINE TESTS
    // =========================================================================
    @Nested
    @DisplayName("1. Centralized Idempotency Engine & Request Fingerprinting")
    class IdempotencyEngineTests {

        @Mock
        private BillingIdempotencyRepository idempotencyRepository;

        private IdempotencyKeyValidator keyValidator;
        private IdempotencyFingerprintService fingerprintService;
        private IdempotencyServiceImpl idempotencyService;

        @BeforeEach
        void setUp() {
            keyValidator = new IdempotencyKeyValidator();
            fingerprintService = new IdempotencyFingerprintService(objectMapper);
            idempotencyService = new IdempotencyServiceImpl(
                    idempotencyRepository,
                    keyValidator,
                    fingerprintService,
                    objectMapper
            );
            when(idempotencyRepository.saveAndFlush(any(BillingIdempotencyEntity.class)))
                    .thenAnswer(inv -> inv.getArgument(0));
        }

        @Test
        @DisplayName("Replays cached response without re-executing operation on identical request key and payload")
        void testSameKeySamePayloadReturnsCachedResultWithoutReexecution() throws Exception {
            String key = "idem-order-12345";
            String scope = "ORDER:100";

            Map<String, Object> payload = Map.of("orderId", "order_123", "amount", 5000);
            String fingerprint = fingerprintService.calculateFingerprint(payload);

            Map<String, String> cachedData = Map.of("status", "SUCCESS", "txId", "TX-1001");
            String cachedJson = objectMapper.writeValueAsString(cachedData);

            BillingIdempotencyEntity existing = BillingIdempotencyEntity.builder()
                    .idempotencyKey(key)
                    .scope(scope)
                    .operationType(IdempotencyOperationType.PAYMENT_EXECUTE)
                    .requestFingerprint(fingerprint)
                    .status(IdempotencyRecordStatus.SUCCEEDED)
                    .responsePayload(cachedJson)
                    .fencingToken(1L)
                    .createdAt(LocalDateTime.now())
                    .expiresAt(LocalDateTime.now().plusHours(24))
                    .build();

            when(idempotencyRepository.findByScopeAndIdempotencyKey(anyString(), eq(key)))
                    .thenReturn(Optional.of(existing));

            AtomicInteger executionCount = new AtomicInteger(0);

            @SuppressWarnings("unchecked")
            Map<String, String> result = idempotencyService.execute(
                    key, scope, null, IdempotencyOperationType.PAYMENT_EXECUTE,
                    payload, Map.class, () -> {
                        executionCount.incrementAndGet();
                        return Map.of("status", "NEW_EXECUTION");
                    }
            );

            assertThat(result).isNotNull();
            assertThat(result.get("status")).isEqualTo("SUCCESS");
            assertThat(result.get("txId")).isEqualTo("TX-1001");
            assertThat(executionCount.get()).isEqualTo(0); // Supplier never invoked!
        }

        @Test
        @DisplayName("Detects request payload tampering with same key and throws IdempotencyConflictException")
        void testSameKeyDifferingPayloadThrowsIdempotencyConflictException() {
            String key = "idem-order-tamper-01";
            String scope = "ORDER:100";

            Map<String, Object> originalPayload = Map.of("orderId", "order_123", "amount", 5000);
            String originalFingerprint = fingerprintService.calculateFingerprint(originalPayload);

            BillingIdempotencyEntity existing = BillingIdempotencyEntity.builder()
                    .idempotencyKey(key)
                    .scope(scope)
                    .operationType(IdempotencyOperationType.PAYMENT_EXECUTE)
                    .requestFingerprint(originalFingerprint)
                    .status(IdempotencyRecordStatus.SUCCEEDED)
                    .fencingToken(1L)
                    .createdAt(LocalDateTime.now())
                    .expiresAt(LocalDateTime.now().plusHours(24))
                    .build();

            when(idempotencyRepository.findByScopeAndIdempotencyKey(anyString(), eq(key)))
                    .thenReturn(Optional.of(existing));

            // Tampered payload with different amount
            Map<String, Object> tamperedPayload = Map.of("orderId", "order_123", "amount", 10000);

            assertThatThrownBy(() ->
                    idempotencyService.execute(
                            key, scope, null, IdempotencyOperationType.PAYMENT_EXECUTE,
                            tamperedPayload, String.class, () -> "SUCCESS"
                    )
            ).isInstanceOf(IdempotencyConflictException.class)
             .hasMessageContaining(key);
        }

        @Test
        @DisplayName("Rejects concurrent in-flight operation with IdempotencyInProgressException")
        void testActiveOperationThrowsIdempotencyInProgressException() {
            String key = "idem-in-progress-01";
            String scope = "REFUND:200";

            Map<String, Object> payload = Map.of("refundAmount", 2500);
            String fingerprint = fingerprintService.calculateFingerprint(payload);

            BillingIdempotencyEntity inProgress = BillingIdempotencyEntity.builder()
                    .idempotencyKey(key)
                    .scope(scope)
                    .operationType(IdempotencyOperationType.REFUND_PROCESS)
                    .requestFingerprint(fingerprint)
                    .status(IdempotencyRecordStatus.IN_PROGRESS)
                    .ownerWorkerId("worker-alpha")
                    .attemptCount(1)
                    .fencingToken(1L)
                    .lastHeartbeatAt(LocalDateTime.now())
                    .createdAt(LocalDateTime.now())
                    .expiresAt(LocalDateTime.now().plusMinutes(15)) // Lease active
                    .build();

            when(idempotencyRepository.findByScopeAndIdempotencyKey(anyString(), eq(key)))
                    .thenReturn(Optional.of(inProgress));

            assertThatThrownBy(() ->
                    idempotencyService.execute(
                            key, scope, null, IdempotencyOperationType.REFUND_PROCESS,
                            payload, String.class, () -> "REFUNDED"
                    )
            ).isInstanceOf(IdempotencyInProgressException.class)
             .hasMessageContaining(key);
        }

        @Test
        @DisplayName("Rejects retry of operation requiring reconciliation with IdempotencyReconciliationRequiredException")
        void testAmbiguousOrReconciliationStatusThrowsReconciliationRequiredException() {
            String key = "idem-ambiguous-01";
            String scope = "ORDER:500";

            Map<String, Object> payload = Map.of("orderId", "order_timeout");
            String fingerprint = fingerprintService.calculateFingerprint(payload);

            BillingIdempotencyEntity ambiguous = BillingIdempotencyEntity.builder()
                    .idempotencyKey(key)
                    .scope(scope)
                    .operationType(IdempotencyOperationType.PAYMENT_EXECUTE)
                    .requestFingerprint(fingerprint)
                    .status(IdempotencyRecordStatus.RECONCILIATION_REQUIRED)
                    .fencingToken(1L)
                    .createdAt(LocalDateTime.now().minusMinutes(5))
                    .expiresAt(LocalDateTime.now().plusHours(1))
                    .build();

            when(idempotencyRepository.findByScopeAndIdempotencyKey(anyString(), eq(key)))
                    .thenReturn(Optional.of(ambiguous));

            assertThatThrownBy(() ->
                    idempotencyService.execute(
                            key, scope, null, IdempotencyOperationType.PAYMENT_EXECUTE,
                            payload, String.class, () -> "RETRY"
                    )
            ).isInstanceOf(IdempotencyReconciliationRequiredException.class)
             .hasMessageContaining("Authoritative reconciliation required");
        }

        @Test
        @DisplayName("Reclaims expired worker lease with incremented fencing token")
        void testExpiredLeaseReclaimedWithIncrementedFencingToken() {
            String key = "idem-expired-lease-01";
            String scope = "ORDER:900";

            Map<String, Object> payload = Map.of("orderId", "order_crashed_worker");
            String fingerprint = fingerprintService.calculateFingerprint(payload);

            BillingIdempotencyEntity expired = BillingIdempotencyEntity.builder()
                    .idempotencyKey(key)
                    .scope(scope)
                    .operationType(IdempotencyOperationType.PAYMENT_EXECUTE)
                    .requestFingerprint(fingerprint)
                    .status(IdempotencyRecordStatus.IN_PROGRESS)
                    .ownerWorkerId("worker-crashed")
                    .fencingToken(1L)
                    .attemptCount(1)
                    .lastHeartbeatAt(LocalDateTime.now().minusMinutes(30))
                    .createdAt(LocalDateTime.now().minusMinutes(30))
                    .expiresAt(LocalDateTime.now().minusMinutes(10)) // Expired
                    .build();

            when(idempotencyRepository.findByScopeAndIdempotencyKey(anyString(), eq(key)))
                    .thenReturn(Optional.of(expired));

            String result = idempotencyService.execute(
                    key, scope, null, IdempotencyOperationType.PAYMENT_EXECUTE,
                    payload, String.class, () -> "RECOVERED_SUCCESS"
            );

            assertThat(result).isEqualTo("RECOVERED_SUCCESS");
            assertThat(expired.getFencingToken()).isEqualTo(2L); // Incremented from 1L to 2L
            assertThat(expired.getAttemptCount()).isEqualTo(2);
            assertThat(expired.getStatus()).isEqualTo(IdempotencyRecordStatus.SUCCEEDED);
        }

        @Test
        @DisplayName("Directly executes operation without persistence when idempotency key is null or blank")
        void testNullOrBlankKeyBypassesIdempotency() {
            AtomicInteger count = new AtomicInteger(0);

            String result = idempotencyService.execute(
                    null, "SCOPE", 1L, IdempotencyOperationType.PAYMENT_EXECUTE,
                    "payload", String.class, () -> {
                        count.incrementAndGet();
                        return "DIRECT_EXEC";
                    }
            );

            assertThat(result).isEqualTo("DIRECT_EXEC");
            assertThat(count.get()).isEqualTo(1);
            verify(idempotencyRepository, never()).findByScopeAndIdempotencyKey(any(), any());
        }
    }

    // =========================================================================
    // 2. PAYMENT VERIFICATION SECURITY TESTS
    // =========================================================================
    @Nested
    @DisplayName("2. Cryptographic Payment Verification Engine")
    class PaymentVerificationSecurityTests {

        @Mock
        private PaymentTransactionRepository paymentTransactionRepository;
        @Mock
        private CheckoutSessionRepository checkoutSessionRepository;
        @Mock
        private PaymentProviderRegistry providerRegistry;
        @Mock
        private BillingOwnershipGuard billingOwnershipGuard;
        @Mock
        private RazorpayHelperService razorpayHelper;
        @Mock
        private BillingAuditLogRepository auditLogRepository;
        @Mock
        private RazorpayPaymentProviderAdapter razorpayAdapter;

        private PaymentVerificationServiceImpl verificationService;
        private Authentication auth;
        private User actorUser;

        @BeforeEach
        void setUp() {
            verificationService = new PaymentVerificationServiceImpl(
                    paymentTransactionRepository,
                    checkoutSessionRepository,
                    providerRegistry,
                    billingOwnershipGuard,
                    razorpayHelper,
                    auditLogRepository
            );

            actorUser = User.builder()
                    .id(10L)
                    .email("owner@corp.com")
                    .firstName("Corp")
                    .lastName("Owner")
                    .password("secret")
                    .role(Role.USER)
                    .enabled(true)
                    .build();

            UserPrincipal principal = UserPrincipal.create(actorUser);
            auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());

            when(billingOwnershipGuard.resolvePrincipal(any())).thenReturn(actorUser);
            when(providerRegistry.getAdapter(PaymentProviderType.RAZORPAY)).thenReturn(razorpayAdapter);
            when(razorpayAdapter.resolveKeySecret()).thenReturn("valid_secret_xyz12345");
            when(paymentTransactionRepository.save(any(PaymentTransactionEntity.class)))
                    .thenAnswer(inv -> inv.getArgument(0));
        }

        @Test
        @DisplayName("Cryptographically valid HMAC SHA256 payment signature successfully verifies")
        void testValidHmacSha256SignatureSucceeds() {
            String orderId = "order_rzp_12345";
            String paymentId = "pay_rzp_67890";
            String signature = "a1b2c3d4e5f67890123456789abcdef0123456789abcdef0123456789abcdef0";

            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(100L)
                    .transactionNo("TXN-100")
                    .billingAccountId(1L)
                    .providerOrderId(orderId)
                    .provider(PaymentProviderType.RAZORPAY)
                    .status(TransactionStatus.PENDING)
                    .amount(BigDecimal.valueOf(4999.00))
                    .currency("INR")
                    .build();

            when(paymentTransactionRepository.findByProviderOrderId(orderId)).thenReturn(Optional.of(tx));
            when(paymentTransactionRepository.findByProviderPaymentId(paymentId)).thenReturn(Optional.empty());
            when(razorpayAdapter.verifyPaymentSignature(orderId, paymentId, signature)).thenReturn(true);

            PaymentVerificationCommand cmd = PaymentVerificationCommand.builder()
                    .providerOrderId(orderId)
                    .providerPaymentId(paymentId)
                    .providerSignature(signature)
                    .billingAccountId(1L)
                    .expectedAmount(BigDecimal.valueOf(4999.00))
                    .expectedCurrency("INR")
                    .build();

            PaymentVerificationResult result = verificationService.verifyPayment(cmd, auth);

            assertThat(result.isVerified()).isTrue();
            assertThat(result.getOutcome()).isEqualTo(PaymentVerificationOutcome.VERIFIED_SUCCESS);
            assertThat(tx.getStatus()).isEqualTo(TransactionStatus.SUCCEEDED);
            assertThat(tx.getProviderPaymentId()).isEqualTo(paymentId);
            verify(paymentTransactionRepository).save(tx);
        }

        @Test
        @DisplayName("Missing or blank provider secret fails closed with FAIL_CLOSED_MISSING_SECRET")
        void testMissingOrBlankSecretFailsClosed() {
            String orderId = "order_rzp_nosecret";
            String paymentId = "pay_rzp_nosecret";

            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(101L)
                    .transactionNo("TXN-101")
                    .billingAccountId(1L)
                    .providerOrderId(orderId)
                    .provider(PaymentProviderType.RAZORPAY)
                    .status(TransactionStatus.PENDING)
                    .amount(BigDecimal.valueOf(1000.00))
                    .currency("INR")
                    .build();

            when(paymentTransactionRepository.findByProviderOrderId(orderId)).thenReturn(Optional.of(tx));
            when(razorpayAdapter.resolveKeySecret()).thenReturn(""); // Blank secret!

            PaymentVerificationCommand cmd = PaymentVerificationCommand.builder()
                    .providerOrderId(orderId)
                    .providerPaymentId(paymentId)
                    .providerSignature("any_sig")
                    .build();

            assertThatThrownBy(() -> verificationService.verifyPayment(cmd, auth))
                    .isInstanceOf(PaymentVerificationSecurityException.class)
                    .satisfies(ex -> {
                        PaymentVerificationSecurityException pse = (PaymentVerificationSecurityException) ex;
                        assertThat(pse.getOutcome()).isEqualTo(PaymentVerificationOutcome.FAIL_CLOSED_MISSING_SECRET);
                    });

            assertThat(tx.getStatus()).isEqualTo(TransactionStatus.FAILED);
        }

        @Test
        @DisplayName("Tampered or invalid signature fails closed with INVALID_SIGNATURE")
        void testInvalidOrTamperedSignatureFailsClosed() {
            String orderId = "order_rzp_tamper";
            String paymentId = "pay_rzp_tamper";
            String tamperedSig = "bad_signature_hash";

            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(102L)
                    .transactionNo("TXN-102")
                    .billingAccountId(1L)
                    .providerOrderId(orderId)
                    .provider(PaymentProviderType.RAZORPAY)
                    .status(TransactionStatus.PENDING)
                    .amount(BigDecimal.valueOf(1000.00))
                    .currency("INR")
                    .build();

            when(paymentTransactionRepository.findByProviderOrderId(orderId)).thenReturn(Optional.of(tx));
            when(paymentTransactionRepository.findByProviderPaymentId(paymentId)).thenReturn(Optional.empty());
            when(razorpayAdapter.verifyPaymentSignature(orderId, paymentId, tamperedSig)).thenReturn(false);

            PaymentVerificationCommand cmd = PaymentVerificationCommand.builder()
                    .providerOrderId(orderId)
                    .providerPaymentId(paymentId)
                    .providerSignature(tamperedSig)
                    .build();

            assertThatThrownBy(() -> verificationService.verifyPayment(cmd, auth))
                    .isInstanceOf(PaymentVerificationSecurityException.class)
                    .satisfies(ex -> {
                        PaymentVerificationSecurityException pse = (PaymentVerificationSecurityException) ex;
                        assertThat(pse.getOutcome()).isEqualTo(PaymentVerificationOutcome.INVALID_SIGNATURE);
                    });

            assertThat(tx.getStatus()).isEqualTo(TransactionStatus.FAILED);
        }

        @Test
        @DisplayName("Provider order mismatch fails with ORDER_MISMATCH")
        void testProviderOrderMismatchFails() {
            String orderId = "order_rzp_expected";

            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(103L)
                    .transactionNo("TXN-103")
                    .billingAccountId(1L)
                    .providerOrderId(orderId)
                    .provider(PaymentProviderType.RAZORPAY)
                    .status(TransactionStatus.PENDING)
                    .amount(BigDecimal.valueOf(1000.00))
                    .currency("INR")
                    .build();

            when(paymentTransactionRepository.findByProviderOrderId("order_rzp_wrong")).thenReturn(Optional.of(tx));

            PaymentVerificationCommand cmd = PaymentVerificationCommand.builder()
                    .providerOrderId("order_rzp_wrong")
                    .providerPaymentId("pay_123")
                    .providerSignature("sig_123")
                    .build();

            assertThatThrownBy(() -> verificationService.verifyPayment(cmd, auth))
                    .isInstanceOf(PaymentVerificationSecurityException.class)
                    .satisfies(ex -> {
                        PaymentVerificationSecurityException pse = (PaymentVerificationSecurityException) ex;
                        assertThat(pse.getOutcome()).isEqualTo(PaymentVerificationOutcome.ORDER_MISMATCH);
                    });
        }

        @Test
        @DisplayName("Amount tampering fails with AMOUNT_MISMATCH")
        void testAmountMismatchFails() {
            String orderId = "order_rzp_amt";
            String paymentId = "pay_rzp_amt";
            String sig = "valid_sig";

            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(104L)
                    .transactionNo("TXN-104")
                    .billingAccountId(1L)
                    .providerOrderId(orderId)
                    .provider(PaymentProviderType.RAZORPAY)
                    .status(TransactionStatus.PENDING)
                    .amount(BigDecimal.valueOf(5000.00)) // Expected 5000
                    .currency("INR")
                    .build();

            when(paymentTransactionRepository.findByProviderOrderId(orderId)).thenReturn(Optional.of(tx));
            when(paymentTransactionRepository.findByProviderPaymentId(paymentId)).thenReturn(Optional.empty());
            when(razorpayAdapter.verifyPaymentSignature(orderId, paymentId, sig)).thenReturn(true);

            // Client/attacker claims only 1000 was paid
            PaymentVerificationCommand cmd = PaymentVerificationCommand.builder()
                    .providerOrderId(orderId)
                    .providerPaymentId(paymentId)
                    .providerSignature(sig)
                    .expectedAmount(BigDecimal.valueOf(1000.00))
                    .build();

            assertThatThrownBy(() -> verificationService.verifyPayment(cmd, auth))
                    .isInstanceOf(PaymentVerificationSecurityException.class)
                    .satisfies(ex -> {
                        PaymentVerificationSecurityException pse = (PaymentVerificationSecurityException) ex;
                        assertThat(pse.getOutcome()).isEqualTo(PaymentVerificationOutcome.AMOUNT_MISMATCH);
                    });

            assertThat(tx.getStatus()).isEqualTo(TransactionStatus.FAILED);
        }

        @Test
        @DisplayName("Currency tampering fails with CURRENCY_MISMATCH")
        void testCurrencyMismatchFails() {
            String orderId = "order_rzp_curr";
            String paymentId = "pay_rzp_curr";
            String sig = "valid_sig";

            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(105L)
                    .transactionNo("TXN-105")
                    .billingAccountId(1L)
                    .providerOrderId(orderId)
                    .provider(PaymentProviderType.RAZORPAY)
                    .status(TransactionStatus.PENDING)
                    .amount(BigDecimal.valueOf(5000.00))
                    .currency("INR") // Authoritative currency is INR
                    .build();

            when(paymentTransactionRepository.findByProviderOrderId(orderId)).thenReturn(Optional.of(tx));
            when(paymentTransactionRepository.findByProviderPaymentId(paymentId)).thenReturn(Optional.empty());
            when(razorpayAdapter.verifyPaymentSignature(orderId, paymentId, sig)).thenReturn(true);

            PaymentVerificationCommand cmd = PaymentVerificationCommand.builder()
                    .providerOrderId(orderId)
                    .providerPaymentId(paymentId)
                    .providerSignature(sig)
                    .expectedCurrency("USD") // Tampered currency
                    .build();

            assertThatThrownBy(() -> verificationService.verifyPayment(cmd, auth))
                    .isInstanceOf(PaymentVerificationSecurityException.class)
                    .satisfies(ex -> {
                        PaymentVerificationSecurityException pse = (PaymentVerificationSecurityException) ex;
                        assertThat(pse.getOutcome()).isEqualTo(PaymentVerificationOutcome.CURRENCY_MISMATCH);
                    });

            assertThat(tx.getStatus()).isEqualTo(TransactionStatus.FAILED);
        }

        @Test
        @DisplayName("Payment ID hijacking across transactions fails with PAYMENT_ID_MISMATCH")
        void testProviderPaymentIdHijackingFails() {
            String orderId = "order_rzp_hijack";
            String paymentId = "pay_rzp_already_used";

            PaymentTransactionEntity currentTx = PaymentTransactionEntity.builder()
                    .id(106L)
                    .transactionNo("TXN-106")
                    .billingAccountId(1L)
                    .providerOrderId(orderId)
                    .provider(PaymentProviderType.RAZORPAY)
                    .status(TransactionStatus.PENDING)
                    .amount(BigDecimal.valueOf(2000.00))
                    .currency("INR")
                    .build();

            PaymentTransactionEntity existingTx = PaymentTransactionEntity.builder()
                    .id(999L) // Belongs to another transaction!
                    .transactionNo("TXN-OTHER-999")
                    .providerPaymentId(paymentId)
                    .status(TransactionStatus.SUCCEEDED)
                    .build();

            when(paymentTransactionRepository.findByProviderOrderId(orderId)).thenReturn(Optional.of(currentTx));
            when(paymentTransactionRepository.findByProviderPaymentId(paymentId)).thenReturn(Optional.of(existingTx));

            PaymentVerificationCommand cmd = PaymentVerificationCommand.builder()
                    .providerOrderId(orderId)
                    .providerPaymentId(paymentId)
                    .providerSignature("some_sig")
                    .build();

            assertThatThrownBy(() -> verificationService.verifyPayment(cmd, auth))
                    .isInstanceOf(PaymentVerificationSecurityException.class)
                    .satisfies(ex -> {
                        PaymentVerificationSecurityException pse = (PaymentVerificationSecurityException) ex;
                        assertThat(pse.getOutcome()).isEqualTo(PaymentVerificationOutcome.PAYMENT_ID_MISMATCH);
                    });

            assertThat(currentTx.getStatus()).isEqualTo(TransactionStatus.FAILED);
        }

        @Test
        @DisplayName("Already processed SUCCEEDED transaction returns idempotent result without re-verifying")
        void testAlreadyProcessedTransactionReturnsIdempotentResult() {
            String orderId = "order_rzp_already_done";

            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(107L)
                    .transactionNo("TXN-107")
                    .billingAccountId(1L)
                    .providerOrderId(orderId)
                    .providerPaymentId("pay_rzp_done")
                    .provider(PaymentProviderType.RAZORPAY)
                    .status(TransactionStatus.SUCCEEDED) // Already succeeded
                    .amount(BigDecimal.valueOf(3000.00))
                    .currency("INR")
                    .subscriptionId(55L)
                    .verificationOutcome("VERIFIED_SUCCESS")
                    .build();

            when(paymentTransactionRepository.findByProviderOrderId(orderId)).thenReturn(Optional.of(tx));

            PaymentVerificationCommand cmd = PaymentVerificationCommand.builder()
                    .providerOrderId(orderId)
                    .providerPaymentId("pay_rzp_done")
                    .providerSignature("sig_ignored")
                    .build();

            PaymentVerificationResult result = verificationService.verifyPayment(cmd, auth);

            assertThat(result.isVerified()).isTrue();
            assertThat(result.getOutcome()).isEqualTo(PaymentVerificationOutcome.ALREADY_PROCESSED);
            assertThat(result.getSubscriptionId()).isEqualTo(55L);
            verify(razorpayAdapter, never()).verifyPaymentSignature(any(), any(), any());
        }

        @Test
        @DisplayName("Terminal state transaction (REFUNDED or FAILED) cannot be verified")
        void testTerminalStateTransactionCannotBeVerified() {
            String orderId = "order_rzp_refunded";

            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(108L)
                    .transactionNo("TXN-108")
                    .billingAccountId(1L)
                    .providerOrderId(orderId)
                    .provider(PaymentProviderType.RAZORPAY)
                    .status(TransactionStatus.REFUNDED) // Terminal state
                    .amount(BigDecimal.valueOf(1000.00))
                    .currency("INR")
                    .build();

            when(paymentTransactionRepository.findByProviderOrderId(orderId)).thenReturn(Optional.of(tx));

            PaymentVerificationCommand cmd = PaymentVerificationCommand.builder()
                    .providerOrderId(orderId)
                    .providerPaymentId("pay_rzp_123")
                    .providerSignature("sig_123")
                    .build();

            assertThatThrownBy(() -> verificationService.verifyPayment(cmd, auth))
                    .isInstanceOf(PaymentVerificationSecurityException.class)
                    .satisfies(ex -> {
                        PaymentVerificationSecurityException pse = (PaymentVerificationSecurityException) ex;
                        assertThat(pse.getOutcome()).isEqualTo(PaymentVerificationOutcome.INVALID_STATE_TRANSITION);
                    });
        }
    }

    // =========================================================================
    // 3. WEBHOOK REPLAY & DEDUPLICATION TESTS
    // =========================================================================
    @Nested
    @DisplayName("3. Webhook Replay Protection & Deduplication")
    class WebhookReplayAndDeduplicationTests {

        @Mock
        private BillingWebhookEventRepository webhookEventRepository;
        @Mock
        private BillingSettingRepository settingRepository;
        @Mock
        private RazorpayHelperService razorpayHelper;
        @Mock
        private PaymentTransactionRepository paymentTransactionRepository;
        @Mock
        private CheckoutSessionRepository checkoutSessionRepository;
        @Mock
        private SubscriptionRepository subscriptionRepository;
        @Mock
        private SubscriptionActivationGuard subscriptionActivationGuard;
        @Mock
        private SuperAdminBillingService superAdminBillingService;
        @Mock
        private RefundRepository refundRepository;
        @Mock
        private BillingAuditLogRepository auditLogRepository;

        private WebhookIngestionServiceImpl ingestionService;
        private WebhookEventProcessingServiceImpl processingService;

        @BeforeEach
        void setUp() {
            ingestionService = new WebhookIngestionServiceImpl(
                    webhookEventRepository,
                    settingRepository,
                    razorpayHelper,
                    objectMapper
            );

            processingService = new WebhookEventProcessingServiceImpl(
                    webhookEventRepository,
                    paymentTransactionRepository,
                    checkoutSessionRepository,
                    subscriptionRepository,
                    subscriptionActivationGuard,
                    superAdminBillingService,
                    refundRepository,
                    auditLogRepository,
                    objectMapper
            );

            BillingSettingEntity secretSetting = new BillingSettingEntity();
            secretSetting.setSettingKey("razorpay_webhook_secret");
            secretSetting.setSettingValue("wh_secret_abcdef123456");
            when(settingRepository.findBySettingKey("razorpay_webhook_secret")).thenReturn(Optional.of(secretSetting));
            lenient().when(webhookEventRepository.findByEventIdForUpdate(any()))
                    .thenAnswer(inv -> webhookEventRepository.findByEventId(inv.getArgument(0)));
            lenient().when(paymentTransactionRepository.findByProviderAndProviderOrderIdForUpdate(any(), anyString()))
                    .thenAnswer(inv -> paymentTransactionRepository.findByProviderOrderId(inv.getArgument(1)));
            org.springframework.test.util.ReflectionTestUtils.setField(
                    processingService, "paymentAllocationService",
                    mock(com.hyrrapp.modules.billing.payment.service.PaymentAllocationService.class));
            org.springframework.test.util.ReflectionTestUtils.setField(
                    processingService, "invoiceRepository",
                    mock(InvoiceRepository.class));
            lenient().when(superAdminBillingService.generateInvoice(any()))
                    .thenReturn(InvoiceEntity.builder().id(1L).build());
        }

        @Test
        @DisplayName("Valid webhook ingestion is persisted with status ACCEPTED")
        void testValidWebhookIngestionAccepted() {
            String payload = "{\"event\":\"payment.captured\",\"id\":\"evt_rzp_valid_01\",\"payload\":{}}";
            String signature = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"; // 64 hex

            when(razorpayHelper.verifyWebhookSignature(any(byte[].class), eq(signature), eq("wh_secret_abcdef123456")))
                    .thenReturn(true);
            when(webhookEventRepository.findByProviderAndProviderEventId(PaymentProviderType.RAZORPAY, "evt_rzp_valid_01"))
                    .thenReturn(Optional.empty());
            when(webhookEventRepository.saveAndFlush(any(BillingWebhookEventEntity.class)))
                    .thenAnswer(inv -> inv.getArgument(0));

            WebhookIngestionResult result = ingestionService.ingestWebhook(
                    PaymentProviderType.RAZORPAY, payload, signature, "evt_rzp_valid_01"
            );

            assertThat(result.isAccepted()).isTrue();
            assertThat(result.isDuplicate()).isFalse();
            assertThat(result.getProviderEventId()).isEqualTo("evt_rzp_valid_01");
            verify(webhookEventRepository).saveAndFlush(any());
        }

        @Test
        @DisplayName("Missing or invalid webhook signature fails closed with 400 rejection")
        void testMissingOrInvalidWebhookSignatureFailsClosed() {
            String payload = "{\"event\":\"payment.captured\"}";

            // 1. Missing signature
            WebhookIngestionResult resMissing = ingestionService.ingestWebhook(
                    PaymentProviderType.RAZORPAY, payload, "", "evt_01"
            );
            assertThat(resMissing.isAccepted()).isFalse();
            assertThat(resMissing.getHttpStatusCode()).isEqualTo(400);

            // 2. Invalid signature
            String badSig = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
            when(razorpayHelper.verifyWebhookSignature(any(String.class), any(String.class), any(String.class))).thenReturn(false);

            WebhookIngestionResult resInvalid = ingestionService.ingestWebhook(
                    PaymentProviderType.RAZORPAY, payload, badSig, "evt_02"
            );
            assertThat(resInvalid.isAccepted()).isFalse();
            assertThat(resInvalid.getHttpStatusCode()).isEqualTo(400);
            assertThat(resInvalid.getMessage()).contains("Invalid webhook signature");
        }

        @Test
        @DisplayName("Duplicate webhook delivery is recognized and marked duplicate without repeating persistence")
        void testDuplicateWebhookDeliveryDeduplicated() {
            String payload = "{\"event\":\"payment.captured\",\"id\":\"evt_rzp_dup_01\"}";
            String signature = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

            when(razorpayHelper.verifyWebhookSignature(any(byte[].class), eq(signature), any(String.class))).thenReturn(true);

            BillingWebhookEventEntity existing = BillingWebhookEventEntity.builder()
                    .eventId("wh_evt_existing_999")
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerEventId("evt_rzp_dup_01")
                    .status(WebhookProcessingStatus.PROCESSED)
                    .build();

            when(webhookEventRepository.findByProviderAndProviderEventId(PaymentProviderType.RAZORPAY, "evt_rzp_dup_01"))
                    .thenReturn(Optional.of(existing));

            WebhookIngestionResult result = ingestionService.ingestWebhook(
                    PaymentProviderType.RAZORPAY, payload, signature, "evt_rzp_dup_01"
            );

            assertThat(result.isDuplicate()).isTrue();
            assertThat(result.getEventId()).isEqualTo("wh_evt_existing_999");
            verify(webhookEventRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("Out-of-order payment.captured webhook on already SUCCEEDED transaction completes idempotently")
        void testWebhookProcessingPaymentCapturedIdempotentOnSucceededTx() {
            String eventId = "wh_evt_succeeded_tx";
            String rawPayload = "{\"event\":\"payment.captured\",\"payload\":{\"payment\":{\"entity\":{\"id\":\"pay_123\",\"order_id\":\"order_123\",\"amount\":500000,\"currency\":\"INR\"}}}}";

            BillingWebhookEventEntity event = BillingWebhookEventEntity.builder()
                    .eventId(eventId)
                    .provider(PaymentProviderType.RAZORPAY)
                    .eventType("payment.captured")
                    .status(WebhookProcessingStatus.ACCEPTED)
                    .rawPayload(rawPayload)
                    .attemptCount(0)
                    .build();

            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(201L)
                    .transactionNo("TXN-201")
                    .providerOrderId("order_123")
                    .status(TransactionStatus.SUCCEEDED) // Already SUCCEEDED
                    .amount(BigDecimal.valueOf(5000.00))
                    .currency("INR")
                    .build();

            when(webhookEventRepository.findByEventId(eventId)).thenReturn(Optional.of(event));
            when(paymentTransactionRepository.findByProviderOrderId("order_123")).thenReturn(Optional.of(tx));
            when(webhookEventRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

            BillingWebhookEventEntity processed = processingService.processEvent(eventId);

            assertThat(processed.getStatus()).isEqualTo(WebhookProcessingStatus.PROCESSED);
            // Must not touch subscription or execute new activations
            verify(subscriptionRepository, never()).save(any());
        }

        @Test
        @DisplayName("Out-of-order payment.captured webhook on REFUNDED transaction rejects reversal")
        void testWebhookProcessingPaymentCapturedReversalRejectedOnRefundedTx() {
            String eventId = "wh_evt_refunded_tx";
            String rawPayload = "{\"event\":\"payment.captured\",\"payload\":{\"payment\":{\"entity\":{\"id\":\"pay_rev\",\"order_id\":\"order_rev\",\"amount\":200000,\"currency\":\"INR\"}}}}";

            BillingWebhookEventEntity event = BillingWebhookEventEntity.builder()
                    .eventId(eventId)
                    .provider(PaymentProviderType.RAZORPAY)
                    .eventType("payment.captured")
                    .status(WebhookProcessingStatus.ACCEPTED)
                    .rawPayload(rawPayload)
                    .attemptCount(0)
                    .build();

            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(202L)
                    .transactionNo("TXN-202")
                    .providerOrderId("order_rev")
                    .status(TransactionStatus.REFUNDED) // Already REFUNDED!
                    .amount(BigDecimal.valueOf(2000.00))
                    .currency("INR")
                    .build();

            when(webhookEventRepository.findByEventId(eventId)).thenReturn(Optional.of(event));
            when(paymentTransactionRepository.findByProviderOrderId("order_rev")).thenReturn(Optional.of(tx));
            when(webhookEventRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

            BillingWebhookEventEntity processed = processingService.processEvent(eventId);

            assertThat(processed.getStatus()).isEqualTo(WebhookProcessingStatus.PROCESSED);
            assertThat(tx.getStatus()).isEqualTo(TransactionStatus.REFUNDED); // Unchanged!
            verify(subscriptionRepository, never()).save(any());
        }

        @Test
        @DisplayName("Amount mismatch between webhook payload and transaction throws NonRetryableWebhookException")
        void testWebhookProcessingAmountMismatchThrowsNonRetryableException() {
            String eventId = "wh_evt_amt_mismatch";
            // Webhook payload claims 100 INR (10000 paise)
            String rawPayload = "{\"event\":\"payment.captured\",\"payload\":{\"payment\":{\"entity\":{\"id\":\"pay_diff\",\"order_id\":\"order_diff\",\"amount\":10000,\"currency\":\"INR\"}}}}";

            BillingWebhookEventEntity event = BillingWebhookEventEntity.builder()
                    .eventId(eventId)
                    .provider(PaymentProviderType.RAZORPAY)
                    .eventType("payment.captured")
                    .status(WebhookProcessingStatus.ACCEPTED)
                    .rawPayload(rawPayload)
                    .attemptCount(0)
                    .build();

            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(203L)
                    .transactionNo("TXN-203")
                    .providerOrderId("order_diff")
                    .status(TransactionStatus.PENDING)
                    .amount(BigDecimal.valueOf(5000.00)) // Expected 5000 INR
                    .currency("INR")
                    .build();

            when(webhookEventRepository.findByEventId(eventId)).thenReturn(Optional.of(event));
            when(paymentTransactionRepository.findByProviderOrderId("order_diff")).thenReturn(Optional.of(tx));
            when(webhookEventRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

            BillingWebhookEventEntity processed = processingService.processEvent(eventId);

            assertThat(processed.getStatus()).isEqualTo(WebhookProcessingStatus.FAILED);
            assertThat(processed.getFailureCategory()).isEqualTo("AMOUNT_MISMATCH");
        }
    }

    // =========================================================================
    // 4. REFUND PROTECTION & CONCURRENT BALANCE INTEGRITY
    // =========================================================================
    @Nested
    @DisplayName("4. Refund Protection & Concurrent Balance Integrity")
    class RefundProtectionAndBalanceIntegrityTests {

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
        private PaymentProviderRegistry providerRegistry;
        @Mock
        private RefundEligibilityService eligibilityService;
        @Mock
        private RefundApprovalService approvalService;
        @Mock
        private BillingNotificationService notificationService;
        @Mock
        private IdempotencyService idempotencyService;
        @Mock
        private PaymentProviderAdapter providerAdapter;

        private RefundOrchestrationServiceImpl refundService;

        @BeforeEach
        void setUp() {
            refundService = new RefundOrchestrationServiceImpl(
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
        }

        @Test
        @DisplayName("Re-evaluates remaining refundable balance under row lock and blocks concurrent balance exhaustion")
        void testConcurrentBalanceExhaustionPreventedUnderRowLock() {
            Long txId = 301L;
            BigDecimal requestedAmount = BigDecimal.valueOf(3000.00);

            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(txId)
                    .transactionNo("TXN-301")
                    .billingAccountId(1L)
                    .status(TransactionStatus.SUCCEEDED)
                    .amount(BigDecimal.valueOf(5000.00))
                    .build();

            RefundEligibilityResponseDto initialEligible = RefundEligibilityResponseDto.builder()
                    .eligible(true)
                    .remainingRefundableAmount(BigDecimal.valueOf(5000.00))
                    .requiresApproval(false)
                    .build();

            RefundRequestDto request = RefundRequestDto.builder()
                    .transactionId(txId)
                    .billingAccountId(1L)
                    .amount(requestedAmount)
                    .reason("Duplicate charge")
                    .build();

            when(transactionRepository.findByIdForUpdate(txId)).thenReturn(Optional.of(tx));
            // Simulate that while waiting for lock, a concurrent refund reserved 4000, leaving only 1000
            when(eligibilityService.getRemainingRefundableAmount(txId)).thenReturn(BigDecimal.valueOf(1000.00));

            assertThatThrownBy(() ->
                    refundService.createAndReserveRefund(request, initialEligible, 10L, "actor@corp.com", "127.0.0.1")
            ).isInstanceOf(IllegalStateException.class)
             .hasMessageContaining("Concurrent balance exhaustion");

            // No refund entity should be saved
            verify(refundRepository, never()).save(any());
        }

        @Test
        @DisplayName("Refund exceeding total refundable amount is rejected during eligibility check")
        void testRefundExceedingRemainingBalanceRejected() {
            Long txId = 302L;
            BigDecimal requestedAmount = BigDecimal.valueOf(10000.00);

            RefundRequestDto request = RefundRequestDto.builder()
                    .transactionId(txId)
                    .billingAccountId(1L)
                    .amount(requestedAmount)
                    .reason("Over refund")
                    .build();

            RefundEligibilityResponseDto ineligible = RefundEligibilityResponseDto.builder()
                    .eligible(false)
                    .remainingRefundableAmount(BigDecimal.valueOf(5000.00))
                    .rejectionReasons(List.of("Requested amount 10000.00 exceeds refundable balance 5000.00"))
                    .build();

            when(eligibilityService.evaluateEligibility(txId, 1L, requestedAmount)).thenReturn(ineligible);

            assertThatThrownBy(() ->
                    refundService.requestRefund(request, 10L, "actor@corp.com", "127.0.0.1")
            ).isInstanceOf(IllegalStateException.class)
             .hasMessageContaining("Refund request is not eligible");

            verify(refundRepository, never()).save(any());
        }

        @Test
        @DisplayName("Provider timeout or ambiguous status marks refund REQUIRES_RECONCILIATION without false success")
        void testProviderTimeoutDuringRefundMarkedRequiresReconciliation() {
            Long refundId = 401L;
            String refundNo = "REF-401";

            RefundEntity refund = RefundEntity.builder()
                    .id(refundId)
                    .refundNo(refundNo)
                    .transactionId(100L)
                    .status(RefundStatus.SUBMISSION_PENDING)
                    .amount(BigDecimal.valueOf(2500.00))
                    .currency("INR")
                    .build();

            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(100L)
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerPaymentId("pay_rzp_timeout")
                    .status(TransactionStatus.SUCCEEDED)
                    .build();

            when(refundRepository.findById(refundId)).thenReturn(Optional.of(refund));
            when(transactionRepository.findById(100L)).thenReturn(Optional.of(tx));
            when(providerRegistry.getAdapter(PaymentProviderType.RAZORPAY)).thenReturn(providerAdapter);

            // Provider throws timeout exception
            when(providerAdapter.initiateRefund(any())).thenThrow(
                    new PaymentProviderException(PaymentProviderType.RAZORPAY,
                            PaymentErrorCategory.TIMEOUT, "Network timeout contacting Razorpay")
            );

            refundService.executeProviderSubmission(refundId, "admin@corp.com");

            assertThat(refund.getStatus()).isEqualTo(RefundStatus.REQUIRES_RECONCILIATION);
            assertThat(refund.getFailureCategory()).isEqualTo("PROVIDER_TIMEOUT");
            // Must NOT mark SUCCEEDED or FAILED
            assertThat(refund.getRefundedAmount()).isNull();
        }
    }

    // =========================================================================
    // 5. SUBSCRIPTION ACTIVATION GUARD & RENEWAL UNIQUENESS
    // =========================================================================
    @Nested
    @DisplayName("5. Subscription Activation Guard & Renewal Uniqueness")
    class SubscriptionActivationAndRenewalUniquenessTests {

        private final SubscriptionActivationGuard activationGuard = new SubscriptionActivationGuard();

        @Mock
        private SubscriptionRenewalRepository renewalRepository;
        @Mock
        private SubscriptionRepository subscriptionRepository;
        @Mock
        private RenewalEligibilityService eligibilityService;
        @Mock
        private RenewalPricingService pricingService;
        @Mock
        private RecurringPaymentExecutionService paymentExecutionService;
        @Mock
        private BillingScheduleCalculator scheduleCalculator;
        @Mock
        private PaymentTransactionRepository transactionRepository;
        @Mock
        private BillingSettingRepository settingRepository;

        private SubscriptionRenewalServiceImpl renewalService;

        @BeforeEach
        void setUp() {
            renewalService = new SubscriptionRenewalServiceImpl(
                    subscriptionRepository,
                    renewalRepository,
                    eligibilityService,
                    pricingService,
                    paymentExecutionService,
                    scheduleCalculator,
                    transactionRepository,
                    settingRepository
            );
        }

        @Test
        @DisplayName("SubscriptionActivationGuard strictly blocks unverified or non-SUCCEEDED transaction")
        void testSubscriptionActivationGuardRejectsUnverifiedPayment() {
            // Case 1: PENDING transaction
            PaymentTransactionEntity pendingTx = PaymentTransactionEntity.builder()
                    .id(501L)
                    .transactionNo("TXN-PENDING")
                    .status(TransactionStatus.PENDING)
                    .amount(BigDecimal.valueOf(999.00))
                    .build();

            assertThatThrownBy(() -> activationGuard.assertPaymentVerifiedBeforeActivation(pendingTx))
                    .isInstanceOf(PaymentVerificationSecurityException.class)
                    .satisfies(ex -> {
                        PaymentVerificationSecurityException pse = (PaymentVerificationSecurityException) ex;
                        assertThat(pse.getOutcome()).isEqualTo(PaymentVerificationOutcome.PROVIDER_STATUS_UNRESOLVED);
                    });

            // Case 2: SUCCEEDED but lacking cryptographic verification outcome
            PaymentTransactionEntity unverifiedTx = PaymentTransactionEntity.builder()
                    .id(502L)
                    .transactionNo("TXN-UNVERIFIED")
                    .status(TransactionStatus.SUCCEEDED)
                    .amount(BigDecimal.valueOf(999.00))
                    .verificationOutcome(null) // Lacks outcome!
                    .build();

            assertThatThrownBy(() -> activationGuard.assertPaymentVerifiedBeforeActivation(unverifiedTx))
                    .isInstanceOf(PaymentVerificationSecurityException.class)
                    .satisfies(ex -> {
                        PaymentVerificationSecurityException pse = (PaymentVerificationSecurityException) ex;
                        assertThat(pse.getOutcome()).isEqualTo(PaymentVerificationOutcome.INVALID_SIGNATURE);
                    });
        }

        @Test
        @DisplayName("SubscriptionActivationGuard allows verified SUCCEEDED transaction with complete provider IDs")
        void testSubscriptionActivationGuardAllowsVerifiedPayment() {
            PaymentTransactionEntity verifiedTx = PaymentTransactionEntity.builder()
                    .id(503L)
                    .transactionNo("TXN-VERIFIED")
                    .status(TransactionStatus.SUCCEEDED)
                    .amount(BigDecimal.valueOf(999.00))
                    .providerOrderId("order_valid_123")
                    .providerPaymentId("pay_valid_456")
                    .verificationOutcome(PaymentVerificationOutcome.VERIFIED_SUCCESS.name())
                    .build();

            // Must execute without exception
            activationGuard.assertPaymentVerifiedBeforeActivation(verifiedTx);
        }

        @Test
        @DisplayName("Detects existing completed renewal occurrenceRef and returns it idempotently without re-charging")
        void testDuplicateRenewalOccurrenceRefReturnsExistingIdempotently() {
            Long subId = 601L;
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime periodStart = now;
            LocalDateTime periodEnd = now.plusMonths(1);

            SubscriptionEntity sub = SubscriptionEntity.builder()
                    .id(subId)
                    .userId(101L)
                    .billingAccountId(1L)
                    .status(SubscriptionStatus.ACTIVE)
                    .planId(10L)
                    .currentPeriodEnd(periodStart)
                    .build();

            RenewalEligibilityResult eligible = RenewalEligibilityResult.builder()
                    .eligible(true)
                    .action(RenewalEligibilityResult.EligibilityAction.RENEW)
                    .effectivePlanId(10L)
                    .build();

            when(eligibilityService.evaluateEligibility(eq(sub), any())).thenReturn(eligible);
            when(scheduleCalculator.calculateNextPeriodEnd(any(LocalDateTime.class), anyInt(), any(), anyInt()))
                    .thenReturn(periodEnd);

            String expectedOccurrenceRef = "REN-" + subId + "-" + periodStart.toLocalDate() + "-" + periodEnd.toLocalDate();

            SubscriptionRenewalEntity existingCompleted = SubscriptionRenewalEntity.builder()
                    .id(901L)
                    .subscriptionId(subId)
                    .billingAccountId(1L)
                    .periodStart(periodStart)
                    .periodEnd(periodEnd)
                    .renewalOccurrenceRef(expectedOccurrenceRef)
                    .status(RenewalStatus.COMPLETED)
                    .build();

            when(renewalRepository.findByRenewalOccurrenceRef(expectedOccurrenceRef))
                    .thenReturn(Optional.of(existingCompleted));

            SubscriptionRenewalEntity result = renewalService.processSingleRenewal(sub, "scheduler-worker");

            assertThat(result).isNotNull();
            assertThat(result.getId()).isEqualTo(901L);
            assertThat(result.getStatus()).isEqualTo(RenewalStatus.COMPLETED);
            // Must NOT execute payment or create new renewal record
            verify(paymentExecutionService, never()).executeRecurringCharge(any());
            verify(renewalRepository, never()).save(any());
        }
    }
}

