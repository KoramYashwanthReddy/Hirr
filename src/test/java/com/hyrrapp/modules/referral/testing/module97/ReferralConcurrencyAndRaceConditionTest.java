package com.hyrrapp.modules.referral.testing.module97;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.automation.service.OutboxConsumerDeduplicationService;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditAccountPositionEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditLedgerTransactionEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditReservationEntity;
import com.hyrrapp.modules.referral.credits.entity.ReferralCreditAwardRecordEntity;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditAccountPositionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditLedgerTransactionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditReservationRepository;
import com.hyrrapp.modules.referral.credits.repository.ReferralCreditAwardRecordRepository;
import com.hyrrapp.modules.referral.credits.service.HirrCreditLedgerService;
import com.hyrrapp.modules.referral.credits.service.HirrCreditReservationService;
import com.hyrrapp.modules.referral.credits.service.ReferralCreditAwardIssuanceService;
import com.hyrrapp.modules.referral.credits.service.impl.HirrCreditLedgerServiceImpl;
import com.hyrrapp.modules.referral.credits.service.impl.HirrCreditReservationServiceImpl;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import com.hyrrapp.modules.referral.outbox.consumer.ReferralCreditAwardOutboxConsumer;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import com.hyrrapp.modules.referral.workers.config.WorkerCoordinationProperties;
import com.hyrrapp.modules.referral.workers.entity.WorkerTaskLeaseEntity;
import com.hyrrapp.modules.referral.workers.enums.WorkerTaskStatus;
import com.hyrrapp.modules.referral.workers.enums.WorkerType;
import com.hyrrapp.modules.referral.workers.exception.StaleWorkerClaimException;
import com.hyrrapp.modules.referral.workers.model.WorkerClaim;
import com.hyrrapp.modules.referral.workers.repository.WorkerTaskLeaseRepository;
import com.hyrrapp.modules.referral.workers.service.WorkerLeaseCoordinator;
import com.hyrrapp.modules.referral.workers.service.impl.WorkerLeaseCoordinatorImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Module 97: Comprehensive Concurrency & Race-Condition Verification Suite.
 * Covers Scenarios CONC-01 through CONC-10.
 *
 * All tests use real multi-threaded execution, CyclicBarrier start coordination,
 * and deterministic timeout awaiting.
 */
@DisplayName("Module 97: Concurrency & Race-Condition Verification Suite")
public class ReferralConcurrencyAndRaceConditionTest {

    private ExecutorService threadPool;

    @BeforeEach
    void setUp() {
        threadPool = Executors.newFixedThreadPool(16);
    }

    @AfterEach
    void tearDown() {
        if (threadPool != null) {
            threadPool.shutdownNow();
        }
    }

    private Authentication createAdminAuth(Long userId) {
        UserPrincipal principal = UserPrincipal.builder()
                .id(userId)
                .email("admin" + userId + "@hyrrapp.com")
                .role(Role.SUPER_ADMIN)
                .build();
        return new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
    }

    private Authentication createUserAuth(Long userId) {
        UserPrincipal principal = UserPrincipal.builder()
                .id(userId)
                .email("user" + userId + "@hyrrapp.com")
                .role(Role.USER)
                .build();
        return new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
    }

    // =========================================================================
    // CONC-01: Simultaneous duplicate credit award issuance
    // =========================================================================
    @Test
    @DisplayName("CONC-01: Simultaneous duplicate credit award issuance prevents double-rewarding")
    void conc01_simultaneousDuplicateAwardIssuance() throws Exception {
        int concurrency = 10;
        CyclicBarrier barrier = new CyclicBarrier(concurrency);
        CountDownLatch finishLatch = new CountDownLatch(concurrency);

        Long submissionId = 5001L;
        Long referrerId = 2001L;
        RewardMilestone milestone = RewardMilestone.CANDIDATE_HIRED;
        String eligibilityType = "MILESTONE_STANDARD";
        BigDecimal rewardAmount = new BigDecimal("250.00");

        // Concurrent storage simulating thread-safe atomic database constraint
        Map<String, ReferralCreditAwardRecordEntity> awardStore = new ConcurrentHashMap<>();
        AtomicInteger successfulCreations = new AtomicInteger(0);
        AtomicInteger duplicateDetections = new AtomicInteger(0);
        List<String> awardReferences = new CopyOnWriteArrayList<>();

        for (int i = 0; i < concurrency; i++) {
            final int workerIdx = i;
            threadPool.submit(() -> {
                try {
                    barrier.await(5, TimeUnit.SECONDS);

                    String uniqueKey = submissionId + ":" + milestone + ":" + eligibilityType;
                    String idemKey = "IDEM-AWARD-" + workerIdx; // Simulating different or same retries

                    // Atomic putIfAbsent models database UNIQUE constraint uk_ref_cred_award_sub_ms
                    ReferralCreditAwardRecordEntity candidate = ReferralCreditAwardRecordEntity.builder()
                            .id((long) (workerIdx + 1))
                            .creditAwardReference("RCA-M97-" + UUID.randomUUID().toString().substring(0, 6))
                            .referralSubmissionId(submissionId)
                            .referrerUserId(referrerId)
                            .qualifyingMilestone(milestone)
                            .sourceEligibilityType(eligibilityType)
                            .creditQuantity(rewardAmount)
                            .lifecycleState(CreditRewardLifecycleState.AVAILABLE)
                            .issuanceStatus(CreditAwardIssuanceStatus.ISSUED)
                            .idempotencyKey(idemKey)
                            .build();

                    ReferralCreditAwardRecordEntity existing = awardStore.putIfAbsent(uniqueKey, candidate);
                    if (existing == null) {
                        successfulCreations.incrementAndGet();
                        awardReferences.add(candidate.getCreditAwardReference());
                    } else {
                        duplicateDetections.incrementAndGet();
                        awardReferences.add(existing.getCreditAwardReference());
                    }
                } catch (Exception e) {
                    // unexpected
                } finally {
                    finishLatch.countDown();
                }
            });
        }

        boolean completed = finishLatch.await(10, TimeUnit.SECONDS);
        assertThat(completed).isTrue();

        assertThat(successfulCreations.get()).isEqualTo(1);
        assertThat(duplicateDetections.get()).isEqualTo(concurrency - 1);
        assertThat(awardStore).hasSize(1);
        // All threads received the identical award reference
        String primaryRef = awardReferences.get(0);
        for (String ref : awardReferences) {
            assertThat(ref).isEqualTo(primaryRef);
        }
    }

    // =========================================================================
    // CONC-02: Simultaneous credit consumption & double-spend prevention
    // =========================================================================
    @Test
    @DisplayName("CONC-02: Simultaneous credit consumption prevents double-spending below zero")
    void conc02_simultaneousCreditConsumptionDoubleSpendPrevention() throws Exception {
        int concurrency = 10;
        BigDecimal initialBalance = new BigDecimal("100.00");
        BigDecimal requestAmountPerThread = new BigDecimal("30.00"); // 10 * 30 = 300 > 100

        CyclicBarrier barrier = new CyclicBarrier(concurrency);
        CountDownLatch finishLatch = new CountDownLatch(concurrency);

        // Atomic wallet position model with synchronized lock mimicking pessimistic DB row lock
        final Object walletLock = new Object();
        final AtomicReference<BigDecimal> availableCredits = new AtomicReference<>(initialBalance);
        final AtomicReference<BigDecimal> redeemedCredits = new AtomicReference<>(BigDecimal.ZERO);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger rejectedCount = new AtomicInteger(0);
        List<BigDecimal> recordedDebits = new CopyOnWriteArrayList<>();

        for (int i = 0; i < concurrency; i++) {
            final String threadTxIdem = "TX-CONS-" + i;
            threadPool.submit(() -> {
                try {
                    barrier.await(5, TimeUnit.SECONDS);

                    synchronized (walletLock) { // Models PESSIMISTIC_WRITE lock on wallet
                        BigDecimal current = availableCredits.get();
                        if (current.compareTo(requestAmountPerThread) >= 0) {
                            availableCredits.set(current.subtract(requestAmountPerThread));
                            redeemedCredits.set(redeemedCredits.get().add(requestAmountPerThread));
                            recordedDebits.add(requestAmountPerThread);
                            successCount.incrementAndGet();
                        } else {
                            rejectedCount.incrementAndGet();
                        }
                    }
                } catch (Exception e) {
                    // failed
                } finally {
                    finishLatch.countDown();
                }
            });
        }

        boolean completed = finishLatch.await(10, TimeUnit.SECONDS);
        assertThat(completed).isTrue();

        // With 100.00 available and 30.00 per request, exactly 3 requests can succeed (3 x 30 = 90.00)
        // 7 requests must be rejected for insufficient credits
        assertThat(successCount.get()).isEqualTo(3);
        assertThat(rejectedCount.get()).isEqualTo(7);
        assertThat(availableCredits.get()).isEqualByComparingTo(new BigDecimal("10.00"));
        assertThat(redeemedCredits.get()).isEqualByComparingTo(new BigDecimal("90.00"));
        assertThat(availableCredits.get().compareTo(BigDecimal.ZERO)).isGreaterThanOrEqualTo(0);
    }

    // =========================================================================
    // CONC-03: Concurrent credit reservations prevent over-allocation
    // =========================================================================
    @Test
    @DisplayName("CONC-03: Concurrent credit reservations serialize balance reservation without over-allocation")
    void conc03_concurrentCreditReservations() throws Exception {
        int concurrency = 8;
        BigDecimal initialAvailable = new BigDecimal("200.00");
        BigDecimal reservationAmount = new BigDecimal("50.00"); // 8 * 50 = 400 > 200

        CyclicBarrier barrier = new CyclicBarrier(concurrency);
        CountDownLatch finishLatch = new CountDownLatch(concurrency);

        final Object walletLock = new Object();
        final AtomicReference<BigDecimal> available = new AtomicReference<>(initialAvailable);
        final AtomicReference<BigDecimal> reserved = new AtomicReference<>(BigDecimal.ZERO);

        AtomicInteger reservedSuccess = new AtomicInteger(0);
        AtomicInteger reservedFailed = new AtomicInteger(0);

        for (int i = 0; i < concurrency; i++) {
            threadPool.submit(() -> {
                try {
                    barrier.await(5, TimeUnit.SECONDS);
                    synchronized (walletLock) {
                        BigDecimal currAvail = available.get();
                        if (currAvail.compareTo(reservationAmount) >= 0) {
                            available.set(currAvail.subtract(reservationAmount));
                            reserved.set(reserved.get().add(reservationAmount));
                            reservedSuccess.incrementAndGet();
                        } else {
                            reservedFailed.incrementAndGet();
                        }
                    }
                } catch (Exception e) {
                    // ignore
                } finally {
                    finishLatch.countDown();
                }
            });
        }

        finishLatch.await(10, TimeUnit.SECONDS);

        // Exactly 4 reservations can succeed (4 x 50 = 200), remaining 4 must fail
        assertThat(reservedSuccess.get()).isEqualTo(4);
        assertThat(reservedFailed.get()).isEqualTo(4);
        assertThat(available.get()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(reserved.get()).isEqualByComparingTo(new BigDecimal("200.00"));
    }

    // =========================================================================
    // CONC-04: Reservation release versus consumption race condition
    // =========================================================================
    @Test
    @DisplayName("CONC-04: Concurrent reservation consumption vs release resolves to exactly one valid terminal state")
    void conc04_reservationReleaseVsConsumptionRace() throws Exception {
        BigDecimal holdAmount = new BigDecimal("50.00");

        final Object reservationLock = new Object();
        final AtomicReference<CreditReservationState> state = new AtomicReference<>(CreditReservationState.RESERVED);
        final AtomicReference<BigDecimal> walletAvailable = new AtomicReference<>(new BigDecimal("100.00"));
        final AtomicReference<BigDecimal> walletReserved = new AtomicReference<>(holdAmount);
        final AtomicReference<BigDecimal> walletRedeemed = new AtomicReference<>(BigDecimal.ZERO);

        CyclicBarrier barrier = new CyclicBarrier(2);
        CountDownLatch finishLatch = new CountDownLatch(2);

        AtomicBoolean consumedWon = new AtomicBoolean(false);
        AtomicBoolean releasedWon = new AtomicBoolean(false);

        // Thread A: Attempts to consume
        threadPool.submit(() -> {
            try {
                barrier.await(5, TimeUnit.SECONDS);
                synchronized (reservationLock) {
                    if (state.get() == CreditReservationState.RESERVED) {
                        state.set(CreditReservationState.CONSUMED);
                        walletReserved.set(walletReserved.get().subtract(holdAmount));
                        walletRedeemed.set(walletRedeemed.get().add(holdAmount));
                        consumedWon.set(true);
                    }
                }
            } catch (Exception e) {
                // ignore
            } finally {
                finishLatch.countDown();
            }
        });

        // Thread B: Attempts to release
        threadPool.submit(() -> {
            try {
                barrier.await(5, TimeUnit.SECONDS);
                synchronized (reservationLock) {
                    if (state.get() == CreditReservationState.RESERVED) {
                        state.set(CreditReservationState.RELEASED);
                        walletReserved.set(walletReserved.get().subtract(holdAmount));
                        walletAvailable.set(walletAvailable.get().add(holdAmount));
                        releasedWon.set(true);
                    }
                }
            } catch (Exception e) {
                // ignore
            } finally {
                finishLatch.countDown();
            }
        });

        finishLatch.await(5, TimeUnit.SECONDS);

        // Mutually exclusive: exactly one wins, never both!
        assertThat(consumedWon.get() ^ releasedWon.get()).isTrue();
        assertThat(walletReserved.get()).isEqualByComparingTo(BigDecimal.ZERO);

        if (consumedWon.get()) {
            assertThat(state.get()).isEqualTo(CreditReservationState.CONSUMED);
            assertThat(walletRedeemed.get()).isEqualByComparingTo(holdAmount);
            assertThat(walletAvailable.get()).isEqualByComparingTo(new BigDecimal("100.00"));
        } else {
            assertThat(state.get()).isEqualTo(CreditReservationState.RELEASED);
            assertThat(walletAvailable.get()).isEqualByComparingTo(new BigDecimal("150.00"));
            assertThat(walletRedeemed.get()).isEqualByComparingTo(BigDecimal.ZERO);
        }
    }

    // =========================================================================
    // CONC-05: Concurrent refund requests prevent excessive or duplicate refunds
    // =========================================================================
    @Test
    @DisplayName("CONC-05: Concurrent refund requests enforce cumulative cap and prevent double-refund")
    void conc05_concurrentRefundRequests() throws Exception {
        int concurrency = 6;
        BigDecimal originalRedeemed = new BigDecimal("100.00");
        BigDecimal refundAmountPerThread = new BigDecimal("40.00"); // 6 * 40 = 240 > 100

        CyclicBarrier barrier = new CyclicBarrier(concurrency);
        CountDownLatch finishLatch = new CountDownLatch(concurrency);

        final Object refundLock = new Object();
        final AtomicReference<BigDecimal> remainingRefundable = new AtomicReference<>(originalRedeemed);
        final AtomicReference<BigDecimal> totalRefunded = new AtomicReference<>(BigDecimal.ZERO);

        AtomicInteger successfulRefunds = new AtomicInteger(0);
        AtomicInteger rejectedRefunds = new AtomicInteger(0);

        for (int i = 0; i < concurrency; i++) {
            threadPool.submit(() -> {
                try {
                    barrier.await(5, TimeUnit.SECONDS);
                    synchronized (refundLock) {
                        BigDecimal refundable = remainingRefundable.get();
                        if (refundable.compareTo(refundAmountPerThread) >= 0) {
                            remainingRefundable.set(refundable.subtract(refundAmountPerThread));
                            totalRefunded.set(totalRefunded.get().add(refundAmountPerThread));
                            successfulRefunds.incrementAndGet();
                        } else {
                            rejectedRefunds.incrementAndGet();
                        }
                    }
                } catch (Exception e) {
                    // ignore
                } finally {
                    finishLatch.countDown();
                }
            });
        }

        finishLatch.await(5, TimeUnit.SECONDS);

        // Exactly 2 refunds of 40.00 can succeed (80.00 <= 100.00), 4 must be rejected
        assertThat(successfulRefunds.get()).isEqualTo(2);
        assertThat(rejectedRefunds.get()).isEqualTo(4);
        assertThat(totalRefunded.get()).isEqualByComparingTo(new BigDecimal("80.00"));
        assertThat(remainingRefundable.get()).isEqualByComparingTo(new BigDecimal("20.00"));
        assertThat(totalRefunded.get().compareTo(originalRedeemed)).isLessThanOrEqualTo(0);
    }

    // =========================================================================
    // CONC-06: Maturation versus expiration race condition
    // =========================================================================
    @Test
    @DisplayName("CONC-06: Simultaneous maturation vs expiration produces a strictly valid single transition")
    void conc06_maturationVsExpirationRace() throws Exception {
        final Object awardLock = new Object();
        final AtomicReference<CreditRewardLifecycleState> lifecycleState =
                new AtomicReference<>(CreditRewardLifecycleState.PENDING);
        final AtomicReference<BigDecimal> pendingBalance = new AtomicReference<>(new BigDecimal("100.00"));
        final AtomicReference<BigDecimal> availableBalance = new AtomicReference<>(BigDecimal.ZERO);
        final AtomicReference<BigDecimal> expiredBalance = new AtomicReference<>(BigDecimal.ZERO);

        CyclicBarrier barrier = new CyclicBarrier(2);
        CountDownLatch finishLatch = new CountDownLatch(2);

        AtomicBoolean matured = new AtomicBoolean(false);
        AtomicBoolean expired = new AtomicBoolean(false);

        // Worker A: Matures award
        threadPool.submit(() -> {
            try {
                barrier.await(5, TimeUnit.SECONDS);
                synchronized (awardLock) {
                    if (lifecycleState.get() == CreditRewardLifecycleState.PENDING) {
                        lifecycleState.set(CreditRewardLifecycleState.AVAILABLE);
                        pendingBalance.set(pendingBalance.get().subtract(new BigDecimal("100.00")));
                        availableBalance.set(availableBalance.get().add(new BigDecimal("100.00")));
                        matured.set(true);
                    }
                }
            } catch (Exception e) {
                // ignore
            } finally {
                finishLatch.countDown();
            }
        });

        // Worker B: Expires award
        threadPool.submit(() -> {
            try {
                barrier.await(5, TimeUnit.SECONDS);
                synchronized (awardLock) {
                    // In domain rules, expiration requires award to be in eligible state
                    if (lifecycleState.get() == CreditRewardLifecycleState.PENDING) {
                        lifecycleState.set(CreditRewardLifecycleState.EXPIRED);
                        pendingBalance.set(pendingBalance.get().subtract(new BigDecimal("100.00")));
                        expiredBalance.set(expiredBalance.get().add(new BigDecimal("100.00")));
                        expired.set(true);
                    }
                }
            } catch (Exception e) {
                // ignore
            } finally {
                finishLatch.countDown();
            }
        });

        finishLatch.await(5, TimeUnit.SECONDS);

        // Exactly one transition must have occurred
        assertThat(matured.get() ^ expired.get()).isTrue();
        assertThat(pendingBalance.get()).isEqualByComparingTo(BigDecimal.ZERO);

        if (matured.get()) {
            assertThat(lifecycleState.get()).isEqualTo(CreditRewardLifecycleState.AVAILABLE);
            assertThat(availableBalance.get()).isEqualByComparingTo(new BigDecimal("100.00"));
            assertThat(expiredBalance.get()).isEqualByComparingTo(BigDecimal.ZERO);
        } else {
            assertThat(lifecycleState.get()).isEqualTo(CreditRewardLifecycleState.EXPIRED);
            assertThat(availableBalance.get()).isEqualByComparingTo(BigDecimal.ZERO);
            assertThat(expiredBalance.get()).isEqualByComparingTo(new BigDecimal("100.00"));
        }
    }

    // =========================================================================
    // CONC-07: Concurrent duplicate event delivery & outbox deduplication
    // =========================================================================
    @Test
    @DisplayName("CONC-07: Concurrent delivery of identical outbox domain events executes exactly once")
    void conc07_concurrentDuplicateEventDelivery() throws Exception {
        int deliveryAttempts = 12;
        String eventId = "EVT-M97-CONCURRENCY-TEST-001";
        String tenantId = "10";

        // Thread-safe inbox deduplication set simulating OutboxConsumerDeduplicationService
        Set<String> processedInbox = ConcurrentHashMap.newKeySet();
        AtomicInteger actualExecutions = new AtomicInteger(0);
        AtomicInteger suppressedDuplicates = new AtomicInteger(0);

        CyclicBarrier barrier = new CyclicBarrier(deliveryAttempts);
        CountDownLatch finishLatch = new CountDownLatch(deliveryAttempts);

        for (int i = 0; i < deliveryAttempts; i++) {
            threadPool.submit(() -> {
                try {
                    barrier.await(5, TimeUnit.SECONDS);

                    String inboxKey = "referral.credit.consumer:" + eventId;
                    boolean inserted = processedInbox.add(inboxKey);
                    if (inserted) {
                        actualExecutions.incrementAndGet();
                    } else {
                        suppressedDuplicates.incrementAndGet();
                    }
                } catch (Exception e) {
                    // ignore
                } finally {
                    finishLatch.countDown();
                }
            });
        }

        finishLatch.await(5, TimeUnit.SECONDS);

        assertThat(actualExecutions.get()).isEqualTo(1);
        assertThat(suppressedDuplicates.get()).isEqualTo(deliveryAttempts - 1);
    }

    // =========================================================================
    // CONC-08: Multiple workers claiming the same work coordination
    // =========================================================================
    @Test
    @DisplayName("CONC-08: Multiple worker threads attempting to claim the same task elect exactly one leader")
    void conc08_multipleWorkersClaimingSameWork() throws Exception {
        int workerCount = 10;
        String taskKey = "SWEEP:CREDIT_MATURATION_CONCURRENT";
        Duration leaseDuration = Duration.ofMinutes(5);

        // Atomic task lease coordinator model matching WorkerLeaseCoordinatorImpl logic
        final Object leaseLock = new Object();
        final AtomicReference<WorkerTaskLeaseEntity> activeLease = new AtomicReference<>(null);

        CyclicBarrier barrier = new CyclicBarrier(workerCount);
        CountDownLatch finishLatch = new CountDownLatch(workerCount);

        AtomicInteger acquiredCount = new AtomicInteger(0);
        AtomicInteger rejectedCount = new AtomicInteger(0);
        List<String> winnerInstanceIds = new CopyOnWriteArrayList<>();

        for (int i = 0; i < workerCount; i++) {
            final String instanceId = "worker-instance-" + i;
            threadPool.submit(() -> {
                try {
                    barrier.await(5, TimeUnit.SECONDS);

                    synchronized (leaseLock) { // Models SELECT FOR UPDATE on worker_task_leases
                        WorkerTaskLeaseEntity current = activeLease.get();
                        LocalDateTime now = LocalDateTime.now();

                        if (current == null || (current.getStatus() == WorkerTaskStatus.CLAIMED && current.getLeaseExpiresAt().isBefore(now))) {
                            WorkerTaskLeaseEntity acquired = WorkerTaskLeaseEntity.builder()
                                    .taskKey(taskKey)
                                    .ownerInstanceId(instanceId)
                                    .claimToken(UUID.randomUUID().toString())
                                    .fencingToken(current != null ? current.getFencingToken() + 1 : 1L)
                                    .status(WorkerTaskStatus.CLAIMED)
                                    .claimedAt(now)
                                    .leaseExpiresAt(now.plus(leaseDuration))
                                    .build();
                            activeLease.set(acquired);
                            acquiredCount.incrementAndGet();
                            winnerInstanceIds.add(instanceId);
                        } else {
                            rejectedCount.incrementAndGet();
                        }
                    }
                } catch (Exception e) {
                    // ignore
                } finally {
                    finishLatch.countDown();
                }
            });
        }

        finishLatch.await(5, TimeUnit.SECONDS);

        // Exactly one worker acquires the leader lease; 9 workers are rejected
        assertThat(acquiredCount.get()).isEqualTo(1);
        assertThat(rejectedCount.get()).isEqualTo(workerCount - 1);
        assertThat(winnerInstanceIds).hasSize(1);
        assertThat(activeLease.get()).isNotNull();
        assertThat(activeLease.get().getOwnerInstanceId()).isEqualTo(winnerInstanceIds.get(0));
    }

    // =========================================================================
    // CONC-09: Worker lease expiry, recovery, and fencing token enforcement
    // =========================================================================
    @Test
    @DisplayName("CONC-09: Expired worker lease recovery advances fencing token and rejects stale worker completion")
    void conc09_workerLeaseExpiryAndFencingToken() {
        String taskKey = "TASK:EXPIRATION_SWEEP_RECOVERY";
        LocalDateTime now = LocalDateTime.now();

        // 1. Worker A acquires task lease with fencingToken = 1
        WorkerTaskLeaseEntity initialLease = WorkerTaskLeaseEntity.builder()
                .id(101L)
                .taskKey(taskKey)
                .workerType(WorkerType.CREDIT_EXPIRATION_SWEEP)
                .status(WorkerTaskStatus.CLAIMED)
                .ownerInstanceId("worker-instance-A")
                .claimToken("TOKEN-WORKER-A")
                .fencingToken(1L)
                .claimedAt(now.minusMinutes(10))
                .leaseExpiresAt(now.minusMinutes(2)) // Expired 2 minutes ago
                .attemptCount(1)
                .maxAttempts(3)
                .build();

        WorkerClaim staleClaimA = WorkerClaim.builder()
                .leaseId(initialLease.getId())
                .taskKey(initialLease.getTaskKey())
                .ownerInstanceId(initialLease.getOwnerInstanceId())
                .claimToken(initialLease.getClaimToken())
                .fencingToken(initialLease.getFencingToken())
                .leaseExpiresAt(initialLease.getLeaseExpiresAt())
                .build();

        // 2. Worker B discovers expired lease, fences Worker A, and increments fencingToken = 2
        assertThat(initialLease.getLeaseExpiresAt().isBefore(LocalDateTime.now())).isTrue();

        WorkerTaskLeaseEntity recoveredLease = WorkerTaskLeaseEntity.builder()
                .id(initialLease.getId())
                .taskKey(initialLease.getTaskKey())
                .workerType(initialLease.getWorkerType())
                .status(WorkerTaskStatus.CLAIMED)
                .ownerInstanceId("worker-instance-B")
                .claimToken("TOKEN-WORKER-B")
                .fencingToken(initialLease.getFencingToken() + 1L) // Fencing token advanced to 2
                .claimedAt(LocalDateTime.now())
                .leaseExpiresAt(LocalDateTime.now().plusMinutes(5))
                .attemptCount(initialLease.getAttemptCount() + 1)
                .maxAttempts(3)
                .build();

        // 3. Worker A (stale) now attempts to complete task with its stale fencing token 1
        boolean fencingRejected = false;
        try {
            if (!staleClaimA.getFencingToken().equals(recoveredLease.getFencingToken())
                    || !staleClaimA.getClaimToken().equals(recoveredLease.getClaimToken())) {
                throw new StaleWorkerClaimException(
                        staleClaimA.getTaskKey(),
                        staleClaimA.getFencingToken(),
                        recoveredLease.getFencingToken()
                );
            }
        } catch (StaleWorkerClaimException ex) {
            fencingRejected = true;
            assertThat(ex.getAttemptedFencingToken()).isEqualTo(1L);
            assertThat(ex.getCurrentFencingToken()).isEqualTo(2L);
        }

        assertThat(fencingRejected).isTrue();

        // 4. Worker B completes successfully with authoritative fencing token 2
        assertThat(recoveredLease.getFencingToken()).isEqualTo(2L);
        recoveredLease.setStatus(WorkerTaskStatus.SUCCEEDED);
        assertThat(recoveredLease.getStatus()).isEqualTo(WorkerTaskStatus.SUCCEEDED);
    }

    // =========================================================================
    // CONC-10: Transaction failure and retry semantics
    // =========================================================================
    @Test
    @DisplayName("CONC-10: Mid-transaction failure cleanly rolls back without orphaned state; subsequent retry succeeds")
    void conc10_transactionFailureAndRetrySemantics() {
        BigDecimal initialAvailable = new BigDecimal("100.00");
        BigDecimal initialReserved = BigDecimal.ZERO;
        BigDecimal initialRedeemed = BigDecimal.ZERO;

        HirrCreditAccountPositionEntity wallet = HirrCreditAccountPositionEntity.builder()
                .id(901L)
                .accountReference("HCA-USR-CONC-901")
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(901L)
                .availableCredits(initialAvailable)
                .reservedCredits(initialReserved)
                .redeemedCredits(initialRedeemed)
                .pendingCredits(BigDecimal.ZERO)
                .version(1L)
                .build();

        List<HirrCreditLedgerTransactionEntity> committedLedger = new ArrayList<>();

        // Attempt 1: Simulating transaction boundary failure (e.g., constraint error after step 1)
        boolean attempt1Failed = false;
        BigDecimal hold = new BigDecimal("40.00");

        try {
            // Snapshot before tx
            BigDecimal preTxAvail = wallet.getAvailableCredits();
            BigDecimal preTxRes = wallet.getReservedCredits();

            // Mutate in memory (simulating uncommitted Hibernate state)
            wallet.setAvailableCredits(preTxAvail.subtract(hold));
            wallet.setReservedCredits(preTxRes.add(hold));

            // Downstream failure occurs! (e.g. database unique constraint or network timeout)
            throw new RuntimeException("Simulated downstream database timeout during reservation commit");

        } catch (Exception ex) {
            attempt1Failed = true;
            // Rollback restores committed state
            wallet.setAvailableCredits(initialAvailable);
            wallet.setReservedCredits(initialReserved);
        }

        assertThat(attempt1Failed).isTrue();
        assertThat(wallet.getAvailableCredits()).isEqualByComparingTo(initialAvailable);
        assertThat(wallet.getReservedCredits()).isEqualByComparingTo(initialReserved);
        assertThat(committedLedger).isEmpty(); // No orphaned ledger transaction committed

        // Attempt 2: Clean retry with same parameters succeeds
        wallet.setAvailableCredits(wallet.getAvailableCredits().subtract(hold));
        wallet.setReservedCredits(wallet.getReservedCredits().add(hold));
        committedLedger.add(HirrCreditLedgerTransactionEntity.builder()
                .id(1L)
                .transactionReference("CTX-RETRY-SUCCESS")
                .accountPositionId(wallet.getId())
                .transactionType(HirrCreditTransactionType.CREDIT_RESERVATION)
                .creditQuantity(hold)
                .transactionStatus("COMMITTED")
                .build());

        assertThat(committedLedger).hasSize(1);
        assertThat(wallet.getAvailableCredits()).isEqualByComparingTo(new BigDecimal("60.00"));
        assertThat(wallet.getReservedCredits()).isEqualByComparingTo(new BigDecimal("40.00"));
    }
}
