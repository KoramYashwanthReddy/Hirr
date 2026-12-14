package com.hyrrapp.modules.billing;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.ErrorResponse;
import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.common.exception.ErrorCode;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.billing.concurrency.ConcurrencyConflictRegistry;
import com.hyrrapp.modules.billing.concurrency.ConcurrencyDiagnosticsDto;
import com.hyrrapp.modules.billing.concurrency.SubscriptionConcurrencyServiceImpl;
import com.hyrrapp.modules.billing.concurrency.SuperAdminConcurrencyDiagnosticsController;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import com.hyrrapp.modules.billing.repository.RefundRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.seat.CompanySeatPolicyEntity;
import com.hyrrapp.modules.billing.seat.repository.CompanySeatAllocationRepository;
import com.hyrrapp.modules.billing.seat.repository.CompanySeatPolicyRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 36: Subscription Database Integrity & Concurrency Control Engine Tests")
class SubscriptionConcurrencyAndIntegritySecurityTest {

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private PaymentTransactionRepository paymentTransactionRepository;

    @Mock
    private RefundRepository refundRepository;

    @Mock
    private CompanySeatPolicyRepository seatPolicyRepository;

    @Mock
    private CompanySeatAllocationRepository seatAllocationRepository;

    @Spy
    private ConcurrencyConflictRegistry conflictRegistry = new ConcurrencyConflictRegistry();

    @InjectMocks
    private SubscriptionConcurrencyServiceImpl concurrencyService;

    @Mock
    private BillingOwnershipGuard billingOwnershipGuard;

    @Mock
    private Authentication authentication;

    @Mock
    private HttpServletRequest httpServletRequest;

    @BeforeEach
    void setUp() {
        conflictRegistry.reset();
    }

    @Nested
    @DisplayName("Pessimistic Renewal Concurrency Tests")
    class RenewalConcurrencyTests {

        @Test
        @DisplayName("Should advance billing period safely under pessimistic write lock")
        void shouldAdvancePeriodSafelyUnderLock() {
            Long subId = 100L;
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime expectedEnd = now.plusDays(30);
            LocalDateTime newEnd = expectedEnd.plusDays(30);

            SubscriptionEntity entity = SubscriptionEntity.builder()
                    .id(subId)
                    .currentPrice(BigDecimal.valueOf(1999))
                    .status(SubscriptionStatus.ACTIVE)
                    .currentPeriodStart(now)
                    .currentPeriodEnd(expectedEnd)
                    .version(1L)
                    .build();

            when(subscriptionRepository.findByIdForUpdate(subId)).thenReturn(Optional.of(entity));
            when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

            SubscriptionEntity updated = concurrencyService.executeConcurrencySafeRenewal(subId, expectedEnd, newEnd, "worker-1");

            assertThat(updated).isNotNull();
            assertThat(updated.getCurrentPeriodEnd()).isEqualTo(newEnd);
            assertThat(updated.getNextBillingDate()).isEqualTo(newEnd);
            verify(subscriptionRepository).findByIdForUpdate(subId);
            verify(subscriptionRepository).save(entity);
            assertThat(conflictRegistry.getSnapshot().getDuplicateRenewalsSuppressedCount()).isEqualTo(0);
        }

        @Test
        @DisplayName("Should detect and suppress duplicate renewal when period was already advanced")
        void shouldSuppressDuplicateRenewalWhenPeriodAlreadyAdvanced() {
            Long subId = 101L;
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime expectedEnd = now.plusDays(30);
            LocalDateTime alreadyAdvancedEnd = now.plusDays(60);

            SubscriptionEntity entity = SubscriptionEntity.builder()
                    .id(subId)
                    .currentPrice(BigDecimal.valueOf(1999))
                    .status(SubscriptionStatus.ACTIVE)
                    .currentPeriodStart(expectedEnd)
                    .currentPeriodEnd(alreadyAdvancedEnd) // Already advanced by a concurrent worker
                    .version(2L)
                    .build();

            when(subscriptionRepository.findByIdForUpdate(subId)).thenReturn(Optional.of(entity));

            SubscriptionEntity result = concurrencyService.executeConcurrencySafeRenewal(
                    subId, expectedEnd, expectedEnd.plusDays(30), "worker-2"
            );

            assertThat(result).isNotNull();
            assertThat(result.getCurrentPeriodEnd()).isEqualTo(alreadyAdvancedEnd);
            verify(subscriptionRepository).findByIdForUpdate(subId);
            verify(subscriptionRepository, never()).save(any(SubscriptionEntity.class));
            assertThat(conflictRegistry.getSnapshot().getDuplicateRenewalsSuppressedCount()).isEqualTo(1);
        }
    }

    @Nested
    @DisplayName("Pessimistic Double Refund Prevention Tests")
    class RefundConcurrencyTests {

        @Test
        @DisplayName("Should allow refund when cumulative amount is within authorized transaction limit")
        void shouldAllowRefundWithinLimit() {
            Long txId = 200L;
            BigDecimal txAmount = BigDecimal.valueOf(5000);
            BigDecimal existingRefund = BigDecimal.valueOf(2000);
            BigDecimal newRefund = BigDecimal.valueOf(2500);

            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(txId)
                    .transactionNo("TXN-200")
                    .amount(txAmount)
                    .currency("INR")
                    .status(TransactionStatus.SUCCEEDED)
                    .customerId(10L)
                    .customerType(PlanAudience.INDIVIDUAL_USER)
                    .build();

            when(paymentTransactionRepository.findByIdForUpdate(txId)).thenReturn(Optional.of(tx));
            when(refundRepository.sumRefundsForTransaction(txId)).thenReturn(existingRefund);

            boolean result = concurrencyService.executeConcurrencySafeRefund(txId, newRefund, "Customer dissatisfied", "idem-ref-1");

            assertThat(result).isTrue();
            verify(paymentTransactionRepository).findByIdForUpdate(txId);
            verify(refundRepository).save(any(RefundEntity.class));
            assertThat(conflictRegistry.getSnapshot().getDoubleRefundsPreventedCount()).isEqualTo(0);
        }

        @Test
        @DisplayName("Should reject and record conflict when concurrent refunds would exceed transaction amount")
        void shouldRejectDoubleRefundExceedingAmount() {
            Long txId = 201L;
            BigDecimal txAmount = BigDecimal.valueOf(5000);
            BigDecimal existingRefund = BigDecimal.valueOf(4000);
            BigDecimal newRefund = BigDecimal.valueOf(1500); // 4000 + 1500 = 5500 > 5000!

            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(txId)
                    .transactionNo("TXN-201")
                    .amount(txAmount)
                    .currency("INR")
                    .status(TransactionStatus.SUCCEEDED)
                    .customerId(10L)
                    .customerType(PlanAudience.INDIVIDUAL_USER)
                    .build();

            when(paymentTransactionRepository.findByIdForUpdate(txId)).thenReturn(Optional.of(tx));
            when(refundRepository.sumRefundsForTransaction(txId)).thenReturn(existingRefund);

            assertThatThrownBy(() -> concurrencyService.executeConcurrencySafeRefund(txId, newRefund, "Test excess", "idem-ref-2"))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("Refund would exceed authorized transaction amount");

            verify(refundRepository, never()).save(any(RefundEntity.class));
            assertThat(conflictRegistry.getSnapshot().getDoubleRefundsPreventedCount()).isEqualTo(1);
        }

        @Test
        @DisplayName("Should detect idempotency replay for previously submitted refund")
        void shouldDetectIdempotencyReplayForRefund() {
            String idempotencyKey = "idem-ref-duplicate";
            RefundEntity existing = RefundEntity.builder()
                    .id(50L)
                    .refundNo("REF-EXISTING")
                    .idempotencyKey(idempotencyKey)
                    .build();

            when(refundRepository.findByTransactionIdAndIdempotencyKey(300L, idempotencyKey))
                    .thenReturn(Optional.of(existing));

            boolean result = concurrencyService.executeConcurrencySafeRefund(300L, BigDecimal.valueOf(500), "Replay", idempotencyKey);

            assertThat(result).isTrue();
            verify(paymentTransactionRepository, never()).findByIdForUpdate(anyLong());
            assertThat(conflictRegistry.getSnapshot().getIdempotencyReplaysCount()).isEqualTo(1);
        }
    }

    @Nested
    @DisplayName("Pessimistic Seat Allocation Capacity Tests")
    class SeatAllocationConcurrencyTests {

        @Test
        @DisplayName("Should allow seat allocation when company is under seat capacity")
        void shouldAllowAllocationWithinCapacity() {
            Long companyId = 10L;
            CompanySeatPolicyEntity policy = CompanySeatPolicyEntity.builder()
                    .id(1L)
                    .customSeatLimit(10)
                    .allowOverAllocation(false)
                    .build();

            when(seatPolicyRepository.findByCompanyIdForUpdate(companyId)).thenReturn(Optional.of(policy));
            when(seatAllocationRepository.countActiveAllocationsByCompanyId(companyId)).thenReturn(8L);

            boolean allowed = concurrencyService.executeConcurrencySafeSeatAllocation(companyId, 5L, 100L);

            assertThat(allowed).isTrue();
            verify(seatPolicyRepository).findByCompanyIdForUpdate(companyId);
            assertThat(conflictRegistry.getSnapshot().getSeatAllocationConflictsCount()).isEqualTo(0);
        }

        @Test
        @DisplayName("Should block seat allocation and register conflict when capacity is reached")
        void shouldBlockAllocationWhenCapacityExceeded() {
            Long companyId = 11L;
            CompanySeatPolicyEntity policy = CompanySeatPolicyEntity.builder()
                    .id(2L)
                    .customSeatLimit(5)
                    .allowOverAllocation(false)
                    .build();

            when(seatPolicyRepository.findByCompanyIdForUpdate(companyId)).thenReturn(Optional.of(policy));
            when(seatAllocationRepository.countActiveAllocationsByCompanyId(companyId)).thenReturn(5L);

            assertThatThrownBy(() -> concurrencyService.executeConcurrencySafeSeatAllocation(companyId, 6L, 101L))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("Seat limit reached");

            assertThat(conflictRegistry.getSnapshot().getSeatAllocationConflictsCount()).isEqualTo(1);
        }
    }

    @Nested
    @DisplayName("Optimistic Locking Conflict & Retry Tests")
    class OptimisticLockingTests {

        @Test
        @DisplayName("Should retry and succeed on transient optimistic lock collision")
        void shouldRetryAndSucceedOnOptimisticCollision() {
            Long subId = 400L;
            SubscriptionEntity initial = SubscriptionEntity.builder()
                    .id(subId)
                    .version(1L)
                    .status(SubscriptionStatus.ACTIVE)
                    .currentPrice(BigDecimal.valueOf(999))
                    .build();

            SubscriptionEntity updated = SubscriptionEntity.builder()
                    .id(subId)
                    .version(2L)
                    .status(SubscriptionStatus.ACTIVE)
                    .currentPrice(BigDecimal.valueOf(1499))
                    .build();

            // First call throws optimistic locking failure, second call succeeds
            when(subscriptionRepository.findById(subId))
                    .thenReturn(Optional.of(initial))
                    .thenReturn(Optional.of(updated));

            when(subscriptionRepository.saveAndFlush(any(SubscriptionEntity.class)))
                    .thenThrow(new ObjectOptimisticLockingFailureException(SubscriptionEntity.class, subId))
                    .thenReturn(updated);

            SubscriptionEntity result = concurrencyService.executeOptimisticSubscriptionUpdate(
                    subId,
                    entity -> entity.setCurrentPrice(BigDecimal.valueOf(1499)),
                    3
            );

            assertThat(result).isNotNull();
            assertThat(conflictRegistry.getSnapshot().getOptimisticConflictsCount()).isEqualTo(1);
            verify(subscriptionRepository, times(2)).saveAndFlush(any());
        }

        @Test
        @DisplayName("Should propagate exception when max retries exceeded on optimistic lock conflict")
        void shouldPropagateExceptionWhenMaxRetriesExceeded() {
            Long subId = 401L;
            SubscriptionEntity initial = SubscriptionEntity.builder()
                    .id(subId)
                    .version(1L)
                    .build();

            when(subscriptionRepository.findById(subId)).thenReturn(Optional.of(initial));
            when(subscriptionRepository.saveAndFlush(any(SubscriptionEntity.class)))
                    .thenThrow(new ObjectOptimisticLockingFailureException(SubscriptionEntity.class, subId));

            assertThatThrownBy(() -> concurrencyService.executeOptimisticSubscriptionUpdate(
                    subId,
                    entity -> entity.setStatus(SubscriptionStatus.CANCELED),
                    2
            )).isInstanceOf(ObjectOptimisticLockingFailureException.class);

            assertThat(conflictRegistry.getSnapshot().getOptimisticConflictsCount()).isEqualTo(2);
        }
    }

    @Nested
    @DisplayName("Global Exception Handler Concurrency HTTP 409 Mappings")
    class ExceptionHandlerTests {

        private final GlobalExceptionHandler exceptionHandler = new GlobalExceptionHandler();

        @Test
        @DisplayName("Should map ObjectOptimisticLockingFailureException to HTTP 409 Conflict")
        void shouldMapOptimisticLockExceptionTo409() {
            when(httpServletRequest.getRequestURI()).thenReturn("/api/v1/subscriptions/1");
            ObjectOptimisticLockingFailureException ex =
                    new ObjectOptimisticLockingFailureException(SubscriptionEntity.class, 999L);

            ResponseEntity<ErrorResponse> response = exceptionHandler.handleOptimisticLockException(ex, httpServletRequest);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().getMessage()).containsIgnoringCase("resource was modified concurrently");
        }

        @Test
        @DisplayName("Should map CannotAcquireLockException to HTTP 409 Conflict")
        void shouldMapLockAcquisitionTimeoutTo409() {
            when(httpServletRequest.getRequestURI()).thenReturn("/api/v1/subscriptions/1/renew");
            CannotAcquireLockException ex = new CannotAcquireLockException("Lock timeout on PostgreSQL table");

            ResponseEntity<ErrorResponse> response = exceptionHandler.handlePessimisticLockingException(ex, httpServletRequest);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().getMessage()).contains("Unable to acquire lock on the requested resource");
        }

        @Test
        @DisplayName("Should map DataIntegrityViolationException to HTTP 409 Conflict without leaking SQL internals")
        void shouldMapDataIntegrityViolationTo409() {
            when(httpServletRequest.getRequestURI()).thenReturn("/api/v1/subscriptions/renew");
            DataIntegrityViolationException ex =
                    new DataIntegrityViolationException("duplicate key value violates unique constraint uq_sub_renewal_occurrence");

            ResponseEntity<ErrorResponse> response = exceptionHandler.handleDataIntegrityViolationException(ex, httpServletRequest);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().getMessage()).contains("Database constraint violation occurred");
        }
    }

    @Nested
    @DisplayName("Super Admin Observability & Diagnostics Controller Tests")
    class DiagnosticsControllerTests {

        @Test
        @DisplayName("Should retrieve diagnostics metrics when authenticated as Super Admin")
        void shouldRetrieveDiagnostics() {
            SuperAdminConcurrencyDiagnosticsController controller =
                    new SuperAdminConcurrencyDiagnosticsController(concurrencyService, billingOwnershipGuard);

            conflictRegistry.recordOptimisticConflict("SUBSCRIPTION", "1", "Collision");
            conflictRegistry.recordRenewalSuppressed(2L, "Suppressed duplicate renewal");

            doNothing().when(billingOwnershipGuard).assertSuperAdmin(authentication);

            ResponseEntity<ApiResponse<ConcurrencyDiagnosticsDto>> response = controller.getConcurrencyMetrics(authentication);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().getData().getOptimisticConflictsCount()).isEqualTo(1);
            assertThat(response.getBody().getData().getDuplicateRenewalsSuppressedCount()).isEqualTo(1);
            verify(billingOwnershipGuard).assertSuperAdmin(authentication);
        }

        @Test
        @DisplayName("Should reset diagnostics metrics when requested by Super Admin")
        void shouldResetDiagnostics() {
            SuperAdminConcurrencyDiagnosticsController controller =
                    new SuperAdminConcurrencyDiagnosticsController(concurrencyService, billingOwnershipGuard);

            conflictRegistry.recordRefundPrevented(1L, "Double refund blocked");
            doNothing().when(billingOwnershipGuard).assertSuperAdmin(authentication);

            ResponseEntity<ApiResponse<Void>> response = controller.resetConcurrencyMetrics(authentication);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(conflictRegistry.getSnapshot().getDoubleRefundsPreventedCount()).isEqualTo(0);
            verify(billingOwnershipGuard).assertSuperAdmin(authentication);
        }
    }
}
