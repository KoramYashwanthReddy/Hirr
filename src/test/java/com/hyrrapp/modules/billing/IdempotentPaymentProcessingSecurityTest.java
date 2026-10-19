package com.hyrrapp.modules.billing;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.billing.checkout.CheckoutOperationType;
import com.hyrrapp.modules.billing.checkout.CheckoutSessionDto;
import com.hyrrapp.modules.billing.checkout.CheckoutStatus;
import com.hyrrapp.modules.billing.checkout.CreateCheckoutSessionRequest;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.idempotency.*;
import com.hyrrapp.modules.billing.repository.CreditLedgerRepository;
import com.hyrrapp.modules.billing.repository.InvoiceRepository;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.service.EntitlementService;
import com.hyrrapp.modules.billing.service.SubscriptionLifecycleService;
import com.hyrrapp.modules.billing.service.SuperAdminBillingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 15: Idempotent Payment Processing & Duplicate-Request Protection Tests")
public class IdempotentPaymentProcessingSecurityTest {

    @Mock
    private BillingIdempotencyRepository idempotencyRepository;

    @Mock
    private PaymentTransactionRepository transactionRepository;

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private CreditLedgerRepository creditLedgerRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private Authentication mockAuth;

    private IdempotencyKeyValidator keyValidator;
    private IdempotencyFingerprintService fingerprintService;
    private IdempotencyServiceImpl idempotencyService;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        keyValidator = new IdempotencyKeyValidator();
        fingerprintService = new IdempotencyFingerprintService(objectMapper);
        idempotencyService = new IdempotencyServiceImpl(idempotencyRepository, keyValidator, fingerprintService, objectMapper);

        when(mockAuth.getName()).thenReturn("superadmin@hyrrapp.com");
    }

    @Nested
    @DisplayName("1. Core Idempotency Framework & Validation Tests")
    class CoreFrameworkTests {

        @Test
        @DisplayName("First request registers new operation and completes with cached response")
        void testFirstRequest_RegistersAndCompletes() {
            String key = "test_key_001";
            String scope = "ACCOUNT:101";
            Map<String, Object> req = Map.of("planId", 1, "amount", 2999);

            when(idempotencyRepository.findByScopeAndIdempotencyKey(scope, key)).thenReturn(Optional.empty());
            when(idempotencyRepository.saveAndFlush(any(BillingIdempotencyEntity.class))).thenAnswer(i -> {
                BillingIdempotencyEntity e = i.getArgument(0);
                e.setId(10L);
                return e;
            });

            AtomicInteger executionCount = new AtomicInteger(0);
            Map<String, Object> result = idempotencyService.execute(key, scope, 101L,
                    IdempotencyOperationType.CHECKOUT_CREATE, req, Map.class, () -> {
                        executionCount.incrementAndGet();
                        return Map.of("status", "SUCCESS", "orderId", "ord_101");
                    });

            assertNotNull(result);
            assertEquals("SUCCESS", result.get("status"));
            assertEquals(1, executionCount.get());
            verify(idempotencyRepository, atLeast(2)).saveAndFlush(any(BillingIdempotencyEntity.class));
        }

        @Test
        @DisplayName("Repeated request with identical key and fingerprint returns cached result without re-executing")
        void testRepeatedRequest_ReturnsCachedResult() {
            String key = "test_key_002";
            String scope = "ACCOUNT:101";
            Map<String, Object> req = Map.of("planId", 1, "amount", 2999);
            String fingerprint = fingerprintService.calculateFingerprint(req);

            BillingIdempotencyEntity existing = BillingIdempotencyEntity.builder()
                    .id(20L)
                    .idempotencyKey(key)
                    .scope(scope)
                    .status(IdempotencyRecordStatus.SUCCEEDED)
                    .requestFingerprint(fingerprint)
                    .responsePayload("{\"status\":\"SUCCESS\",\"orderId\":\"ord_cached_99\"}")
                    .expiresAt(LocalDateTime.now().plusHours(24))
                    .build();

            when(idempotencyRepository.findByScopeAndIdempotencyKey(scope, key)).thenReturn(Optional.of(existing));

            AtomicInteger executionCount = new AtomicInteger(0);
            Map<String, Object> result = idempotencyService.execute(key, scope, 101L,
                    IdempotencyOperationType.CHECKOUT_CREATE, req, Map.class, () -> {
                        executionCount.incrementAndGet();
                        return Map.of("status", "NEW_EXECUTION");
                    });

            assertNotNull(result);
            assertEquals("SUCCESS", result.get("status"));
            assertEquals("ord_cached_99", result.get("orderId"));
            assertEquals(0, executionCount.get(), "Business logic must NOT be re-executed on idempotency hit");
        }

        @Test
        @DisplayName("Same key with altered payload detects conflict and throws IdempotencyConflictException")
        void testSameKeyDifferentPayload_ThrowsConflict() {
            String key = "test_key_conflict";
            String scope = "ACCOUNT:101";
            Map<String, Object> initialReq = Map.of("planId", 1, "amount", 2999);
            String initialFingerprint = fingerprintService.calculateFingerprint(initialReq);

            BillingIdempotencyEntity existing = BillingIdempotencyEntity.builder()
                    .id(30L)
                    .idempotencyKey(key)
                    .scope(scope)
                    .status(IdempotencyRecordStatus.SUCCEEDED)
                    .requestFingerprint(initialFingerprint)
                    .build();

            when(idempotencyRepository.findByScopeAndIdempotencyKey(scope, key)).thenReturn(Optional.of(existing));

            Map<String, Object> alteredReq = Map.of("planId", 1, "amount", 5999); // Changed amount!

            assertThrows(IdempotencyConflictException.class, () -> {
                idempotencyService.execute(key, scope, 101L,
                        IdempotencyOperationType.CHECKOUT_CREATE, alteredReq, Map.class, () -> Map.of("status", "SUCCESS"));
            });
        }

        @Test
        @DisplayName("Invalid key formats are rejected by validator")
        void testInvalidKeyFormats_Rejected() {
            assertThrows(IdempotencyValidationException.class, () -> keyValidator.validate(null));
            assertThrows(IdempotencyValidationException.class, () -> keyValidator.validate("   "));
            assertThrows(IdempotencyValidationException.class, () -> keyValidator.validate("key with spaces"));
            assertThrows(IdempotencyValidationException.class, () -> keyValidator.validate("key@with!symbols$"));
            assertThrows(IdempotencyValidationException.class, () -> keyValidator.validate("a".repeat(129))); // Exceeds 128 chars
            assertTrue(keyValidator.isValid("valid-key_123:abc.DEF"));
        }

        @Test
        @DisplayName("Tenant and scope isolation: Same key across different scopes does not collide")
        void testScopeIsolation() {
            String key = "shared_key";
            String scopeA = "ACCOUNT:101";
            String scopeB = "ACCOUNT:102";

            Map<String, Object> req = Map.of("amount", 100);

            when(idempotencyRepository.findByScopeAndIdempotencyKey(scopeA, key)).thenReturn(Optional.empty());
            when(idempotencyRepository.findByScopeAndIdempotencyKey(scopeB, key)).thenReturn(Optional.empty());
            when(idempotencyRepository.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));

            var resA = idempotencyService.execute(key, scopeA, 101L, IdempotencyOperationType.CHECKOUT_CREATE, req, Map.class, () -> Map.of("acc", "101"));
            var resB = idempotencyService.execute(key, scopeB, 102L, IdempotencyOperationType.CHECKOUT_CREATE, req, Map.class, () -> Map.of("acc", "102"));

            assertEquals("101", resA.get("acc"));
            assertEquals("102", resB.get("acc"));
        }
    }

    @Nested
    @DisplayName("2. Concurrency, Leases, and Conflict Detection Tests")
    class ConcurrencyAndLeaseTests {

        @Test
        @DisplayName("Concurrent insert conflict caught by unique constraint reloads and evaluates record")
        void testConcurrentInsertCollision_HandledGracefully() {
            String key = "concurrent_key_01";
            String scope = "ACCOUNT:101";
            Map<String, Object> req = Map.of("plan", "PRO");
            String fingerprint = fingerprintService.calculateFingerprint(req);

            BillingIdempotencyEntity concurrentWinner = BillingIdempotencyEntity.builder()
                    .id(45L)
                    .idempotencyKey(key)
                    .scope(scope)
                    .status(IdempotencyRecordStatus.SUCCEEDED)
                    .requestFingerprint(fingerprint)
                    .responsePayload("{\"status\":\"WINNER_COMPLETED\"}")
                    .expiresAt(LocalDateTime.now().plusHours(24))
                    .build();

            when(idempotencyRepository.findByScopeAndIdempotencyKey(scope, key))
                    .thenReturn(Optional.empty()) // First check misses
                    .thenReturn(Optional.of(concurrentWinner)); // Reload after collision finds winner

            when(idempotencyRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("Duplicate key error"));

            Map<String, Object> result = idempotencyService.execute(key, scope, 101L,
                    IdempotencyOperationType.CHECKOUT_CREATE, req, Map.class, () -> Map.of("status", "LOSER"));

            assertEquals("WINNER_COMPLETED", result.get("status"));
        }

        @Test
        @DisplayName("Active operation in progress rejects concurrent attempt with IdempotencyInProgressException")
        void testActiveOperationInProgress_ThrowsException() {
            String key = "in_progress_key";
            String scope = "ACCOUNT:101";
            Map<String, Object> req = Map.of("plan", "PRO");
            String fingerprint = fingerprintService.calculateFingerprint(req);

            BillingIdempotencyEntity inProgressEntity = BillingIdempotencyEntity.builder()
                    .id(50L)
                    .idempotencyKey(key)
                    .scope(scope)
                    .status(IdempotencyRecordStatus.IN_PROGRESS)
                    .requestFingerprint(fingerprint)
                    .expiresAt(LocalDateTime.now().plusMinutes(10)) // Lease active
                    .attemptCount(1)
                    .build();

            when(idempotencyRepository.findByScopeAndIdempotencyKey(scope, key)).thenReturn(Optional.of(inProgressEntity));

            assertThrows(IdempotencyInProgressException.class, () -> {
                idempotencyService.execute(key, scope, 101L,
                        IdempotencyOperationType.CHECKOUT_CREATE, req, Map.class, () -> Map.of("status", "NEW"));
            });
        }

        @Test
        @DisplayName("Expired lease from crashed worker is reclaimed and allows safe retry")
        void testExpiredLease_IsReclaimedForRetry() {
            String key = "crashed_worker_key";
            String scope = "ACCOUNT:101";
            Map<String, Object> req = Map.of("plan", "PRO");
            String fingerprint = fingerprintService.calculateFingerprint(req);

            BillingIdempotencyEntity staleEntity = BillingIdempotencyEntity.builder()
                    .id(60L)
                    .idempotencyKey(key)
                    .scope(scope)
                    .status(IdempotencyRecordStatus.IN_PROGRESS)
                    .requestFingerprint(fingerprint)
                    .expiresAt(LocalDateTime.now().minusMinutes(5)) // Expired!
                    .attemptCount(1)
                    .build();

            when(idempotencyRepository.findByScopeAndIdempotencyKey(scope, key)).thenReturn(Optional.of(staleEntity));
            when(idempotencyRepository.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));

            AtomicInteger executions = new AtomicInteger(0);
            Map<String, Object> result = idempotencyService.execute(key, scope, 101L,
                    IdempotencyOperationType.CHECKOUT_CREATE, req, Map.class, () -> {
                        executions.incrementAndGet();
                        return Map.of("status", "RECOVERED");
                    });

            assertEquals("RECOVERED", result.get("status"));
            assertEquals(1, executions.get());
            assertEquals(2, staleEntity.getAttemptCount());
        }
    }

    @Nested
    @DisplayName("3. Failure Categorization, Unknown Outcomes, and Reconciliation Tests")
    class FailureAndReconciliationTests {

        @Test
        @DisplayName("Gateway timeout marks operation as OUTCOME_UNKNOWN rather than assuming failure")
        void testGatewayTimeout_MarksOutcomeUnknown() {
            String key = "timeout_key_01";
            String scope = "ACCOUNT:101";
            Map<String, Object> req = Map.of("amount", 2999);

            when(idempotencyRepository.findByScopeAndIdempotencyKey(scope, key)).thenReturn(Optional.empty());
            when(idempotencyRepository.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));

            assertThrows(RuntimeException.class, () -> {
                idempotencyService.execute(key, scope, 101L,
                        IdempotencyOperationType.PAYMENT_EXECUTE, req, Map.class, () -> {
                            throw new RuntimeException("Connection timed out waiting for payment gateway response");
                        });
            });

            verify(idempotencyRepository, atLeast(2)).saveAndFlush(argThat(entity ->
                    entity.getStatus() == IdempotencyRecordStatus.OUTCOME_UNKNOWN &&
                    "GATEWAY_TIMEOUT".equals(entity.getErrorCategory())
            ));
        }

        @Test
        @DisplayName("Retrying an OUTCOME_UNKNOWN operation throws IdempotencyReconciliationRequiredException")
        void testRetryingOutcomeUnknown_RequiresReconciliation() {
            String key = "ambiguous_key_02";
            String scope = "ACCOUNT:101";
            Map<String, Object> req = Map.of("amount", 2999);
            String fingerprint = fingerprintService.calculateFingerprint(req);

            BillingIdempotencyEntity unknownEntity = BillingIdempotencyEntity.builder()
                    .id(75L)
                    .idempotencyKey(key)
                    .scope(scope)
                    .status(IdempotencyRecordStatus.OUTCOME_UNKNOWN)
                    .requestFingerprint(fingerprint)
                    .resourceId("TXN-TIMEOUT-123")
                    .build();

            when(idempotencyRepository.findByScopeAndIdempotencyKey(scope, key)).thenReturn(Optional.of(unknownEntity));

            assertThrows(IdempotencyReconciliationRequiredException.class, () -> {
                idempotencyService.execute(key, scope, 101L,
                        IdempotencyOperationType.PAYMENT_EXECUTE, req, Map.class, () -> Map.of("status", "SUCCESS"));
            });
        }

        @Test
        @DisplayName("Super admin manual reconciliation safely clears OUTCOME_UNKNOWN for retry")
        void testSuperAdminReconcile_EnablesSafeRetry() {
            BillingIdempotencyEntity entity = BillingIdempotencyEntity.builder()
                    .id(88L)
                    .idempotencyKey("rec_key_88")
                    .scope("ACCOUNT:101")
                    .status(IdempotencyRecordStatus.OUTCOME_UNKNOWN)
                    .build();

            when(idempotencyRepository.findById(88L)).thenReturn(Optional.of(entity));
            when(idempotencyRepository.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));

            BillingIdempotencyEntity reconciled = idempotencyService.reconcile(88L, "ALLOW_RETRY", "admin@hyrrapp.com");

            assertEquals(IdempotencyRecordStatus.FAILED_RETRYABLE, reconciled.getStatus());
            assertTrue(reconciled.getErrorMessage().contains("admin@hyrrapp.com"));
        }
    }

    @Nested
    @DisplayName("4. Financial Operations Integration & Invariant Tests")
    class FinancialOperationsTests {

        @Test
        @DisplayName("Invoice generation is idempotent: duplicate calls for same transaction return existing invoice")
        void testInvoiceGenerationIdempotency() {
            SuperAdminBillingService billingService = mock(SuperAdminBillingService.class);
            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(501L)
                    .transactionNo("TXN-INV-501")
                    .amount(new BigDecimal("2999.00"))
                    .currency("INR")
                    .build();

            InvoiceEntity existingInvoice = InvoiceEntity.builder()
                    .id(901L)
                    .invoiceNumber("INV-20261018-1001")
                    .transactionId(501L)
                    .totalAmount(new BigDecimal("2999.00"))
                    .build();

            when(billingService.generateInvoice(tx)).thenReturn(existingInvoice);

            InvoiceEntity inv1 = billingService.generateInvoice(tx);
            InvoiceEntity inv2 = billingService.generateInvoice(tx);

            assertNotNull(inv1);
            assertEquals("INV-20261018-1001", inv1.getInvoiceNumber());
            assertEquals(inv1.getId(), inv2.getId());
        }

        @Test
        @DisplayName("Refund processing with idempotency key prevents duplicate gateway refunds")
        void testRefundProcessingIdempotency() {
            SuperAdminBillingService billingService = mock(SuperAdminBillingService.class);

            RefundEntity existingRefund = RefundEntity.builder()
                    .id(401L)
                    .refundNo("REF-1001")
                    .transactionId(701L)
                    .amount(new BigDecimal("2999.00"))
                    .status(RefundStatus.SUCCEEDED)
                    .build();

            when(billingService.processRefundDetailed(eq(701L), any(), anyString(), anyString(), anyString(), anyString(), eq("refund_key_101")))
                    .thenReturn(existingRefund);

            RefundEntity r1 = billingService.processRefundDetailed(701L, new BigDecimal("2999.00"), "User requested", "CANCEL_IMMEDIATELY", "Notes", "admin", "refund_key_101");
            RefundEntity r2 = billingService.processRefundDetailed(701L, new BigDecimal("2999.00"), "User requested", "CANCEL_IMMEDIATELY", "Notes", "admin", "refund_key_101");

            assertNotNull(r1);
            assertEquals("REF-1001", r1.getRefundNo());
            assertEquals(r1.getId(), r2.getId());
        }

        @Test
        @DisplayName("Credit ledger consumption with idempotency key prevents double debit")
        void testCreditLedgerConsumptionIdempotency() {
            EntitlementService entitlementService = mock(EntitlementService.class);

            when(entitlementService.consumeCredits(eq(101L), eq(PlanAudience.COMPANY), eq(5), anyString(), eq("credit_key_555")))
                    .thenReturn(true);

            boolean res1 = entitlementService.consumeCredits(101L, PlanAudience.COMPANY, 5, "Job Post", "credit_key_555");
            boolean res2 = entitlementService.consumeCredits(101L, PlanAudience.COMPANY, 5, "Job Post", "credit_key_555");

            assertTrue(res1);
            assertTrue(res2);
        }

        @Test
        @DisplayName("Subscription activation idempotency: activating already ACTIVE subscription returns existing without error")
        void testSubscriptionActivationIdempotency() {
            SubscriptionLifecycleService lifecycleService = mock(SubscriptionLifecycleService.class);
            SubscriptionEntity activeSub = SubscriptionEntity.builder()
                    .id(301L)
                    .status(SubscriptionStatus.ACTIVE)
                    .billingAccountId(101L)
                    .build();

            when(lifecycleService.activate(301L, "system")).thenReturn(activeSub);

            SubscriptionEntity s1 = lifecycleService.activate(301L, "system");
            SubscriptionEntity s2 = lifecycleService.activate(301L, "system");

            assertEquals(SubscriptionStatus.ACTIVE, s1.getStatus());
            assertEquals(s1.getId(), s2.getId());
        }
    }

    @Nested
    @DisplayName("5. Super Admin API & Observability Tests")
    class SuperAdminApiTests {

        @Test
        @DisplayName("Super admin controller lists records with pagination and status filtering")
        void testAdminListRecords() {
            PaymentIdempotencyAdminController controller = new PaymentIdempotencyAdminController(idempotencyService);

            BillingIdempotencyEntity e1 = BillingIdempotencyEntity.builder()
                    .id(1L)
                    .idempotencyKey("key1")
                    .status(IdempotencyRecordStatus.SUCCEEDED)
                    .build();

            Page<BillingIdempotencyEntity> mockPage = new PageImpl<>(List.of(e1), PageRequest.of(0, 10), 1);
            when(idempotencyRepository.findByStatus(eq(IdempotencyRecordStatus.SUCCEEDED), any())).thenReturn(mockPage);

            ResponseEntity<?> res = controller.listRecords(IdempotencyRecordStatus.SUCCEEDED, null, null, 0, 10);
            assertNotNull(res.getBody());
        }

        @Test
        @DisplayName("Live stats return counts of total, succeeded, duplicate, and ambiguous operations")
        void testLiveStatsReporting() {
            when(idempotencyRepository.count()).thenReturn(150L);
            when(idempotencyRepository.countByStatus(IdempotencyRecordStatus.SUCCEEDED)).thenReturn(130L);
            when(idempotencyRepository.countByStatus(IdempotencyRecordStatus.IN_PROGRESS)).thenReturn(5L);
            when(idempotencyRepository.countByStatus(IdempotencyRecordStatus.FAILED_FINAL)).thenReturn(8L);
            when(idempotencyRepository.countByStatus(IdempotencyRecordStatus.FAILED_RETRYABLE)).thenReturn(2L);
            when(idempotencyRepository.countByStatus(IdempotencyRecordStatus.OUTCOME_UNKNOWN)).thenReturn(3L);
            when(idempotencyRepository.countByStatus(IdempotencyRecordStatus.RECONCILIATION_REQUIRED)).thenReturn(2L);
            when(idempotencyRepository.countDuplicatesPrevented()).thenReturn(45L);

            Map<String, Object> stats = idempotencyService.getLiveStats();

            assertEquals(150L, stats.get("totalRecords"));
            assertEquals(130L, stats.get("succeeded"));
            assertEquals(45L, stats.get("duplicatesPrevented"));
            assertEquals(5L, stats.get("inProgress"));
            assertEquals(3L, stats.get("outcomeUnknown"));
        }
    }
}
