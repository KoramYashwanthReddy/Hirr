package com.hyrrapp.modules.billing;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.billing.idempotency.*;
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
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 37: Distributed Idempotency & Operation Coordination Engine Security Tests")
public class DistributedIdempotencyAndOperationCoordinationSecurityTest {

    @Mock
    private BillingIdempotencyRepository idempotencyRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private Authentication mockAuth;

    private IdempotencyKeyValidator keyValidator;
    private IdempotencyFingerprintService fingerprintService;
    private IdempotencyServiceImpl idempotencyService;
    private PaymentIdempotencyAdminController adminController;
    private OperationStatusController statusController;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        keyValidator = new IdempotencyKeyValidator();
        fingerprintService = new IdempotencyFingerprintService(objectMapper);
        idempotencyService = new IdempotencyServiceImpl(idempotencyRepository, keyValidator, fingerprintService, objectMapper);
        adminController = new PaymentIdempotencyAdminController(idempotencyService);
        statusController = new OperationStatusController(idempotencyService, companyMemberRepository);

        when(mockAuth.getName()).thenReturn("superadmin@hyrrapp.com");
    }

    @Nested
    @DisplayName("1. Idempotency Key, Fingerprinting & Safe Replay Tests")
    class IdempotencyKeyAndReplayTests {

        @Test
        @DisplayName("First execution registers operation, executes work, and marks SUCCEEDED")
        void testFirstExecution_RegistersAndSucceeds() {
            String key = "op_checkout_001";
            String scope = "ACCOUNT:101";
            Map<String, Object> req = Map.of("planId", 10, "amount", 5000);

            when(idempotencyRepository.findByScopeAndIdempotencyKey(scope, key)).thenReturn(Optional.empty());
            when(idempotencyRepository.saveAndFlush(any(BillingIdempotencyEntity.class))).thenAnswer(inv -> {
                BillingIdempotencyEntity e = inv.getArgument(0);
                e.setId(1L);
                return e;
            });
            when(idempotencyRepository.findById(1L)).thenReturn(Optional.of(
                    BillingIdempotencyEntity.builder()
                            .id(1L)
                            .idempotencyKey(key)
                            .scope(scope)
                            .status(IdempotencyRecordStatus.IN_PROGRESS)
                            .fencingToken(1L)
                            .ownerWorkerId("worker-1")
                            .build()
            ));
            when(idempotencyRepository.completeWithFencing(anyLong(), anyString(), anyLong(), any(), any(), any(), any(), any()))
                    .thenReturn(1);

            AtomicInteger executionCount = new AtomicInteger(0);
            Map<String, Object> result = idempotencyService.execute(key, scope, 101L,
                    IdempotencyOperationType.CHECKOUT_CREATE, req, Map.class, () -> {
                        executionCount.incrementAndGet();
                        return Map.of("checkoutId", "chk_123", "status", "CREATED");
                    });

            assertNotNull(result);
            assertEquals("chk_123", result.get("checkoutId"));
            assertEquals(1, executionCount.get());
        }

        @Test
        @DisplayName("Subsequent execution with identical key and payload replays cached result without side-effects")
        void testSubsequentExecution_ReplaysCachedResult() {
            String key = "op_checkout_002";
            String scope = "ACCOUNT:101";
            Map<String, Object> req = Map.of("planId", 10, "amount", 5000);
            String cachedPayload = "{\"checkoutId\":\"chk_cached_999\",\"status\":\"CREATED\"}";

            BillingIdempotencyEntity existing = BillingIdempotencyEntity.builder()
                    .id(2L)
                    .idempotencyKey(key)
                    .scope(scope)
                    .status(IdempotencyRecordStatus.SUCCEEDED)
                    .requestFingerprint(fingerprintService.calculateFingerprint(req))
                    .responsePayload(cachedPayload)
                    .fencingToken(1L)
                    .build();

            when(idempotencyRepository.findByScopeAndIdempotencyKey(scope, key)).thenReturn(Optional.of(existing));

            AtomicInteger executionCount = new AtomicInteger(0);
            Map<String, Object> result = idempotencyService.execute(key, scope, 101L,
                    IdempotencyOperationType.CHECKOUT_CREATE, req, Map.class, () -> {
                        executionCount.incrementAndGet();
                        return Map.of("checkoutId", "chk_NEW_SHOULD_NOT_RUN");
                    });

            assertNotNull(result);
            assertEquals("chk_cached_999", result.get("checkoutId"));
            assertEquals(0, executionCount.get(), "Side-effect operation must not execute on idempotent replay");
        }

        @Test
        @DisplayName("Reusing key with different request payload triggers IdempotencyConflictException (HTTP 409)")
        void testKeyReuseWithDifferentPayload_ThrowsConflict() {
            String key = "op_checkout_003";
            String scope = "ACCOUNT:101";
            Map<String, Object> originalReq = Map.of("planId", 10, "amount", 5000);
            Map<String, Object> alteredReq = Map.of("planId", 20, "amount", 9999);

            BillingIdempotencyEntity existing = BillingIdempotencyEntity.builder()
                    .id(3L)
                    .idempotencyKey(key)
                    .scope(scope)
                    .status(IdempotencyRecordStatus.SUCCEEDED)
                    .requestFingerprint(fingerprintService.calculateFingerprint(originalReq))
                    .responsePayload("{\"checkoutId\":\"chk_3\"}")
                    .build();

            when(idempotencyRepository.findByScopeAndIdempotencyKey(scope, key)).thenReturn(Optional.of(existing));

            assertThrows(IdempotencyConflictException.class, () ->
                    idempotencyService.execute(key, scope, 101L,
                            IdempotencyOperationType.CHECKOUT_CREATE, alteredReq, Map.class, () -> Map.of("status", "FAIL")));
        }

        @Test
        @DisplayName("Tenant isolation: Identical key in different billing accounts does not conflict")
        void testTenantScopeIsolation() {
            String key = "shared_key_100";
            Map<String, Object> req = Map.of("seatCount", 5);

            when(idempotencyRepository.findByScopeAndIdempotencyKey("ACCOUNT:101", key)).thenReturn(Optional.empty());
            when(idempotencyRepository.findByScopeAndIdempotencyKey("ACCOUNT:102", key)).thenReturn(Optional.empty());
            when(idempotencyRepository.saveAndFlush(any())).thenAnswer(i -> {
                BillingIdempotencyEntity e = i.getArgument(0);
                e.setId(5L);
                return e;
            });
            when(idempotencyRepository.findById(5L)).thenReturn(Optional.of(
                    BillingIdempotencyEntity.builder().id(5L).fencingToken(1L).ownerWorkerId("w1").build()
            ));
            when(idempotencyRepository.completeWithFencing(anyLong(), anyString(), anyLong(), any(), any(), any(), any(), any()))
                    .thenReturn(1);

            Map<String, Object> res1 = idempotencyService.execute(key, null, 101L,
                    IdempotencyOperationType.SEAT_ALLOCATE, req, Map.class, () -> Map.of("allocated", 5));
            Map<String, Object> res2 = idempotencyService.execute(key, null, 102L,
                    IdempotencyOperationType.SEAT_ALLOCATE, req, Map.class, () -> Map.of("allocated", 5));

            assertNotNull(res1);
            assertNotNull(res2);
            verify(idempotencyRepository).findByScopeAndIdempotencyKey("ACCOUNT:101", key);
            verify(idempotencyRepository).findByScopeAndIdempotencyKey("ACCOUNT:102", key);
        }
    }

    @Nested
    @DisplayName("2. Atomic Claiming, Leases & Fencing Token Tests")
    class AtomicClaimingAndFencingTests {

        @Test
        @DisplayName("Concurrent insert collision on register is safely reloaded from DB")
        void testConcurrentInsertCollision_HandledGracefully() {
            String key = "concurrent_key_001";
            String scope = "ACCOUNT:200";
            Map<String, Object> req = Map.of("action", "renew");
            String fingerprint = fingerprintService.calculateFingerprint(req);

            when(idempotencyRepository.findByScopeAndIdempotencyKey(scope, key))
                    .thenReturn(Optional.empty()) // Initial check says not present
                    .thenReturn(Optional.of(BillingIdempotencyEntity.builder() // Concurrent winner reload
                            .id(20L)
                            .idempotencyKey(key)
                            .scope(scope)
                            .status(IdempotencyRecordStatus.SUCCEEDED)
                            .requestFingerprint(fingerprint)
                            .responsePayload("{\"renewed\":true}")
                            .build()));

            when(idempotencyRepository.saveAndFlush(any(BillingIdempotencyEntity.class)))
                    .thenThrow(new DataIntegrityViolationException("Unique constraint uq_billing_idempotency_scope_key violated"));

            BillingIdempotencyEntity claimed = idempotencyService.claimOperation(key, scope, 200L,
                    IdempotencyOperationType.SUBSCRIPTION_RENEW, req, "worker-test", Duration.ofMinutes(15));

            assertNotNull(claimed);
            assertEquals(IdempotencyRecordStatus.SUCCEEDED, claimed.getStatus());
        }

        @Test
        @DisplayName("Active unexpired operation throws IdempotencyInProgressException")
        void testActiveUnexpiredOperation_ThrowsInProgressException() {
            String key = "in_progress_key_001";
            String scope = "ACCOUNT:200";
            Map<String, Object> req = Map.of("action", "renew");

            BillingIdempotencyEntity activeRecord = BillingIdempotencyEntity.builder()
                    .id(21L)
                    .idempotencyKey(key)
                    .scope(scope)
                    .status(IdempotencyRecordStatus.IN_PROGRESS)
                    .requestFingerprint(fingerprintService.calculateFingerprint(req))
                    .expiresAt(LocalDateTime.now().plusMinutes(10))
                    .fencingToken(1L)
                    .attemptCount(1)
                    .build();

            when(idempotencyRepository.findByScopeAndIdempotencyKey(scope, key)).thenReturn(Optional.of(activeRecord));

            assertThrows(IdempotencyInProgressException.class, () ->
                    idempotencyService.claimOperation(key, scope, 200L,
                            IdempotencyOperationType.SUBSCRIPTION_RENEW, req, "worker-2", Duration.ofMinutes(15)));
        }

        @Test
        @DisplayName("Expired lease allows new worker to reclaim with incremented fencing token")
        void testExpiredLease_ReclaimedWithIncrementedFencingToken() {
            String key = "expired_lease_key_001";
            String scope = "ACCOUNT:200";
            Map<String, Object> req = Map.of("action", "renew");

            BillingIdempotencyEntity expiredRecord = BillingIdempotencyEntity.builder()
                    .id(22L)
                    .idempotencyKey(key)
                    .scope(scope)
                    .status(IdempotencyRecordStatus.IN_PROGRESS)
                    .requestFingerprint(fingerprintService.calculateFingerprint(req))
                    .expiresAt(LocalDateTime.now().minusMinutes(5)) // Expired!
                    .ownerWorkerId("worker-crashed")
                    .fencingToken(1L)
                    .attemptCount(1)
                    .build();

            when(idempotencyRepository.findByScopeAndIdempotencyKey(scope, key)).thenReturn(Optional.of(expiredRecord));
            when(idempotencyRepository.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));

            BillingIdempotencyEntity reclaimed = idempotencyService.claimOperation(key, scope, 200L,
                    IdempotencyOperationType.SUBSCRIPTION_RENEW, req, "worker-new", Duration.ofMinutes(15));

            assertNotNull(reclaimed);
            assertEquals("worker-new", reclaimed.getOwnerWorkerId());
            assertEquals(2L, reclaimed.getFencingToken(), "Fencing token must be incremented on lease reclamation");
            assertEquals(2, reclaimed.getAttemptCount());
            assertEquals(IdempotencyRecordStatus.IN_PROGRESS, reclaimed.getStatus());
        }

        @Test
        @DisplayName("Stale worker attempting to complete with obsolete fencing token is rejected with StaleWorkerFencingException")
        void testStaleWorker_RejectedByFencingToken() {
            BillingIdempotencyEntity currentRecord = BillingIdempotencyEntity.builder()
                    .id(23L)
                    .idempotencyKey("fenced_key_001")
                    .fencingToken(2L) // Incremented by a newer worker
                    .ownerWorkerId("worker-new")
                    .status(IdempotencyRecordStatus.IN_PROGRESS)
                    .build();

            when(idempotencyRepository.findById(23L)).thenReturn(Optional.of(currentRecord));

            // Stale worker holding fencing token 1 attempts completion
            assertThrows(StaleWorkerFencingException.class, () ->
                    idempotencyService.completeOperation(23L, "worker-stale", 1L, Map.of("result", "done")));
        }

        @Test
        @DisplayName("Heartbeat extends lease duration for valid owner and fencing token")
        void testHeartbeat_ExtendsLease() {
            BillingIdempotencyEntity entity = BillingIdempotencyEntity.builder()
                    .id(24L)
                    .fencingToken(1L)
                    .ownerWorkerId("worker-active")
                    .status(IdempotencyRecordStatus.IN_PROGRESS)
                    .build();

            when(idempotencyRepository.findById(24L)).thenReturn(Optional.of(entity));
            when(idempotencyRepository.heartbeat(eq(24L), eq("worker-active"), eq(1L), any(), any())).thenReturn(1);

            assertDoesNotThrow(() ->
                    idempotencyService.heartbeat(24L, "worker-active", 1L, Duration.ofMinutes(10)));

            verify(idempotencyRepository).heartbeat(eq(24L), eq("worker-active"), eq(1L), any(), any());
        }
    }

    @Nested
    @DisplayName("3. Ambiguous Outcomes, Reconciliation & Stale Recovery Tests")
    class ReconciliationAndRecoveryTests {

        @Test
        @DisplayName("Marking waiting for external result updates status and provider reference")
        void testMarkWaitingForExternalResult() {
            BillingIdempotencyEntity entity = BillingIdempotencyEntity.builder()
                    .id(30L)
                    .fencingToken(1L)
                    .ownerWorkerId("worker-1")
                    .status(IdempotencyRecordStatus.IN_PROGRESS)
                    .build();

            when(idempotencyRepository.findById(30L)).thenReturn(Optional.of(entity));
            when(idempotencyRepository.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));

            idempotencyService.markWaitingForExternalResult(30L, "worker-1", 1L, "pay_rzp_98765");

            assertEquals(IdempotencyRecordStatus.WAITING_FOR_EXTERNAL_RESULT, entity.getStatus());
            assertEquals("pay_rzp_98765", entity.getProviderOperationRef());
        }

        @Test
        @DisplayName("Operation in WAITING_FOR_EXTERNAL_RESULT or RECONCILIATION_REQUIRED blocks blind retry")
        void testWaitingExternalResult_BlocksBlindRetry() {
            String key = "waiting_key_001";
            String scope = "ACCOUNT:300";
            Map<String, Object> req = Map.of("paymentId", "pay_001");

            BillingIdempotencyEntity waitingEntity = BillingIdempotencyEntity.builder()
                    .id(31L)
                    .idempotencyKey(key)
                    .scope(scope)
                    .status(IdempotencyRecordStatus.RECONCILIATION_REQUIRED)
                    .requestFingerprint(fingerprintService.calculateFingerprint(req))
                    .resourceId("pay_001")
                    .build();

            when(idempotencyRepository.findByScopeAndIdempotencyKey(scope, key)).thenReturn(Optional.of(waitingEntity));

            assertThrows(IdempotencyReconciliationRequiredException.class, () ->
                    idempotencyService.claimOperation(key, scope, 300L,
                            IdempotencyOperationType.PAYMENT_EXECUTE, req, "worker-retry", Duration.ofMinutes(15)));
        }

        @Test
        @DisplayName("Stale recovery transitions abandoned external-result operations to RECONCILIATION_REQUIRED")
        void testStaleRecovery_AwaitingExternalResult_TransitionsToReconciliationRequired() {
            BillingIdempotencyEntity staleExternal = BillingIdempotencyEntity.builder()
                    .id(32L)
                    .idempotencyKey("stale_ext_key")
                    .status(IdempotencyRecordStatus.WAITING_FOR_EXTERNAL_RESULT)
                    .expiresAt(LocalDateTime.now().minusMinutes(10))
                    .attemptCount(1)
                    .build();

            when(idempotencyRepository.findStaleProcessingLeases(any())).thenReturn(List.of(staleExternal));
            when(idempotencyRepository.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));

            int recovered = idempotencyService.recoverStaleOperations();

            assertEquals(1, recovered);
            assertEquals(IdempotencyRecordStatus.RECONCILIATION_REQUIRED, staleExternal.getStatus());
            assertEquals("EXTERNAL_TIMEOUT_RECONCILIATION", staleExternal.getErrorCategory());
        }

        @Test
        @DisplayName("Stale recovery reschedules operations with remaining attempts as RETRY_SCHEDULED")
        void testStaleRecovery_ReschedulesRetryableOperations() {
            BillingIdempotencyEntity staleProcessing = BillingIdempotencyEntity.builder()
                    .id(33L)
                    .idempotencyKey("stale_proc_key")
                    .status(IdempotencyRecordStatus.IN_PROGRESS)
                    .expiresAt(LocalDateTime.now().minusMinutes(5))
                    .attemptCount(1)
                    .ownerWorkerId("worker-crashed")
                    .build();

            when(idempotencyRepository.findStaleProcessingLeases(any())).thenReturn(List.of(staleProcessing));
            when(idempotencyRepository.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));

            int recovered = idempotencyService.recoverStaleOperations();

            assertEquals(1, recovered);
            assertEquals(IdempotencyRecordStatus.RETRY_SCHEDULED, staleProcessing.getStatus());
            assertNull(staleProcessing.getOwnerWorkerId());
        }

        @Test
        @DisplayName("Administrative reconciliation allows safe manual override and resolution")
        void testAdminReconciliation() {
            BillingIdempotencyEntity record = BillingIdempotencyEntity.builder()
                    .id(34L)
                    .status(IdempotencyRecordStatus.RECONCILIATION_REQUIRED)
                    .build();

            when(idempotencyRepository.findById(34L)).thenReturn(Optional.of(record));
            when(idempotencyRepository.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));

            BillingIdempotencyEntity reconciled = idempotencyService.reconcile(34L, "ALLOW_RETRY", "admin@hyrrapp.com");

            assertEquals(IdempotencyRecordStatus.FAILED_RETRYABLE, reconciled.getStatus());
            assertTrue(reconciled.getReconciliationNotes().contains("admin@hyrrapp.com"));
        }
    }

    @Nested
    @DisplayName("4. Tenant Isolation & API Security Tests")
    class TenantIsolationAndApiSecurityTests {

        @Test
        @DisplayName("User from Org A cannot access Org B operation status (AccessDeniedException)")
        void testTenantIsolation_CrossTenantAccessBlocked() {
            BillingIdempotencyEntity entityOrgB = BillingIdempotencyEntity.builder()
                    .id(40L)
                    .idempotencyKey("key_org_b")
                    .scope("ACCOUNT:999")
                    .billingAccountId(999L)
                    .status(IdempotencyRecordStatus.SUCCEEDED)
                    .build();

            when(idempotencyRepository.findById(40L)).thenReturn(Optional.of(entityOrgB));

            // User belongs to Company 888 (different from Org B 999)
            Company comp = Company.builder().id(888L).name("Org A").build();
            CompanyMember member = CompanyMember.builder().company(comp).build();
            when(companyMemberRepository.findByUserId(55L)).thenReturn(List.of(member));

            UserPrincipal userFromOrgA = UserPrincipal.builder()
                    .id(55L)
                    .email("user@orga.com")
                    .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                    .build();

            assertThrows(AccessDeniedException.class, () ->
                    statusController.getOperationStatus("40", userFromOrgA));
        }

        @Test
        @DisplayName("Super Admin can view any operation regardless of tenant scope")
        void testSuperAdmin_CanViewAnyOperation() {
            BillingIdempotencyEntity entity = BillingIdempotencyEntity.builder()
                    .id(41L)
                    .idempotencyKey("key_org_b")
                    .scope("ACCOUNT:999")
                    .billingAccountId(999L)
                    .status(IdempotencyRecordStatus.SUCCEEDED)
                    .build();

            when(idempotencyRepository.findById(41L)).thenReturn(Optional.of(entity));

            UserPrincipal superAdmin = UserPrincipal.builder()
                    .id(1L)
                    .email("admin@hyrrapp.com")
                    .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                    .build();

            ResponseEntity<ApiResponse<OperationStatusResponseDto>> res = statusController.getOperationStatus("41", superAdmin);

            assertNotNull(res);
            assertEquals(200, res.getStatusCode().value());
            assertEquals(IdempotencyRecordStatus.SUCCEEDED, res.getBody().getData().getStatus());
        }

        @Test
        @DisplayName("Non-existent operation returns ResourceNotFoundException")
        void testNonExistentOperation_ReturnsNotFound() {
            when(idempotencyRepository.findById(9999L)).thenReturn(Optional.empty());

            UserPrincipal admin = UserPrincipal.builder()
                    .id(1L)
                    .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                    .build();

            assertThrows(ResourceNotFoundException.class, () ->
                    statusController.getOperationStatus("9999", admin));
        }
    }

    @Nested
    @DisplayName("5. Live Observability & Operational Metrics Tests")
    class ObservabilityAndMetricsTests {

        @Test
        @DisplayName("Live stats aggregates all operation statuses and duplicate prevention metrics")
        void testLiveStats_Aggregation() {
            when(idempotencyRepository.count()).thenReturn(150L);
            when(idempotencyRepository.countByStatus(IdempotencyRecordStatus.SUCCEEDED)).thenReturn(120L);
            when(idempotencyRepository.countByStatus(IdempotencyRecordStatus.IN_PROGRESS)).thenReturn(10L);
            when(idempotencyRepository.countByStatus(IdempotencyRecordStatus.WAITING_FOR_EXTERNAL_RESULT)).thenReturn(5L);
            when(idempotencyRepository.countByStatus(IdempotencyRecordStatus.RETRY_SCHEDULED)).thenReturn(3L);
            when(idempotencyRepository.countByStatus(IdempotencyRecordStatus.FAILED_FINAL)).thenReturn(8L);
            when(idempotencyRepository.countByStatus(IdempotencyRecordStatus.FAILED_RETRYABLE)).thenReturn(2L);
            when(idempotencyRepository.countByStatus(IdempotencyRecordStatus.OUTCOME_UNKNOWN)).thenReturn(1L);
            when(idempotencyRepository.countByStatus(IdempotencyRecordStatus.RECONCILIATION_REQUIRED)).thenReturn(1L);
            when(idempotencyRepository.countDuplicatesPrevented()).thenReturn(45L);

            Map<String, Object> stats = idempotencyService.getLiveStats();

            assertNotNull(stats);
            assertEquals(150L, stats.get("totalRecords"));
            assertEquals(120L, stats.get("succeeded"));
            assertEquals(10L, stats.get("inProgress"));
            assertEquals(5L, stats.get("waitingForExternalResult"));
            assertEquals(45L, stats.get("duplicatesPrevented"));
        }

        @Test
        @DisplayName("Admin controller exposes recovery and metrics endpoints")
        void testAdminControllerEndpoints() {
            when(idempotencyRepository.findStaleProcessingLeases(any())).thenReturn(Collections.emptyList());
            when(idempotencyRepository.count()).thenReturn(10L);

            ResponseEntity<ApiResponse<Map<String, Object>>> recoverRes = adminController.recoverStaleOperations();
            assertNotNull(recoverRes);
            assertEquals(0, recoverRes.getBody().getData().get("recoveredCount"));

            ResponseEntity<ApiResponse<Map<String, Object>>> statsRes = adminController.getLiveStats();
            assertNotNull(statsRes);
            assertEquals(10L, statsRes.getBody().getData().get("totalRecords"));
        }
    }
}
