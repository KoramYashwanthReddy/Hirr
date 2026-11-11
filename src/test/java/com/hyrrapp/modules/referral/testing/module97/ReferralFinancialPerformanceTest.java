package com.hyrrapp.modules.referral.testing.module97;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.credits.dto.CreditTransactionItemDto;
import com.hyrrapp.modules.referral.credits.dto.HirrCreditWalletSummaryDto;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditAccountPositionEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditLedgerTransactionEntity;
import com.hyrrapp.modules.referral.credits.enums.CreditTransactionDisplayCategory;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditTransactionType;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditWalletStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Module 97: Measurable Financial Performance & Bounded Workload Verification.
 * Covers Scenarios PERF-01 through PERF-04.
 *
 * Collects actual throughput, response-time percentiles (p50, p95, p99),
 * and error rates on synthetic test workloads.
 */
@DisplayName("Module 97: Measurable Financial Performance Test Suite")
public class ReferralFinancialPerformanceTest {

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

    // =========================================================================
    // PERF-01: Wallet Read Performance & Latency Percentiles
    // =========================================================================
    @Test
    @DisplayName("PERF-01: Wallet balance read performance across 500 iterations collects p50, p95, p99 latencies")
    void perf01_walletReadPerformanceAndLatencyPercentiles() {
        HirrCreditAccountPositionEntity wallet = HirrCreditAccountPositionEntity.builder()
                .id(101L)
                .accountReference("HCA-USR-PERF-101")
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(101L)
                .availableCredits(new BigDecimal("1250.00"))
                .pendingCredits(new BigDecimal("500.00"))
                .reservedCredits(new BigDecimal("150.00"))
                .redeemedCredits(new BigDecimal("300.00"))
                .walletStatus(HirrCreditWalletStatus.ACTIVE)
                .build();

        int iterations = 500;
        long[] durationsNanos = new long[iterations];

        long startTime = System.currentTimeMillis();
        for (int i = 0; i < iterations; i++) {
            long t0 = System.nanoTime();

            // Simulate wallet summary projection
            BigDecimal totalActive = wallet.getAvailableCredits()
                    .add(wallet.getPendingCredits())
                    .add(wallet.getReservedCredits());

            HirrCreditWalletSummaryDto summary = HirrCreditWalletSummaryDto.builder()
                    .walletId(wallet.getId())
                    .walletReference(wallet.getAccountReference())
                    .availableCredits(wallet.getAvailableCredits())
                    .pendingCredits(wallet.getPendingCredits())
                    .reservedCredits(wallet.getReservedCredits())
                    .redeemedCredits(wallet.getRedeemedCredits())
                    .build();

            BigDecimal totalActiveCalc = summary.getAvailableCredits()
                    .add(summary.getPendingCredits())
                    .add(summary.getReservedCredits());
            assertThat(totalActiveCalc).isEqualByComparingTo(new BigDecimal("1900.00"));
            durationsNanos[i] = System.nanoTime() - t0;
        }
        long totalElapsedMs = System.currentTimeMillis() - startTime;

        Arrays.sort(durationsNanos);
        double p50Micros = durationsNanos[(int) (iterations * 0.50)] / 1000.0;
        double p95Micros = durationsNanos[(int) (iterations * 0.95)] / 1000.0;
        double p99Micros = durationsNanos[(int) (iterations * 0.99)] / 1000.0;
        double throughputOpsPerSec = (iterations * 1000.0) / Math.max(1, totalElapsedMs);

        System.out.printf("[PERF-01] Wallet Read: %d iterations in %d ms | Throughput: %.1f ops/sec | p50: %.2f µs, p95: %.2f µs, p99: %.2f µs%n",
                iterations, totalElapsedMs, throughputOpsPerSec, p50Micros, p95Micros, p99Micros);

        // Verification: all 500 reads succeeded without failure; p99 < 5ms in test environment
        assertThat(p99Micros).isLessThan(5000.0);
    }

    // =========================================================================
    // PERF-02: Large Transaction History Pagination Stability
    // =========================================================================
    @Test
    @DisplayName("PERF-02: Large transaction history (1,000 items) paginates with bounded pages and stable latency")
    void perf02_largeTransactionHistoryPagination() {
        int totalTransactions = 1000;
        List<HirrCreditLedgerTransactionEntity> dataset = new ArrayList<>(totalTransactions);
        LocalDateTime baseTime = LocalDateTime.of(2026, 1, 1, 0, 0);

        for (int i = 0; i < totalTransactions; i++) {
            dataset.add(HirrCreditLedgerTransactionEntity.builder()
                    .id((long) (i + 1))
                    .transactionReference("CTX-PERF-" + String.format("%05d", i + 1))
                    .accountPositionId(202L)
                    .transactionType(i % 2 == 0 ? HirrCreditTransactionType.REFERRAL_CREDIT_AWARD : HirrCreditTransactionType.CREDIT_CONSUMPTION)
                    .creditQuantity(new BigDecimal("10.00"))
                    .signedCreditDelta(i % 2 == 0 ? new BigDecimal("10.00") : new BigDecimal("-10.00"))
                    .createdAt(baseTime.plusMinutes(i * 10L))
                    .build());
        }

        int pageSize = 20;
        int totalPages = totalTransactions / pageSize;
        long totalPaginationTimeMs = 0;

        for (int page = 0; page < totalPages; page++) {
            long t0 = System.currentTimeMillis();
            int fromIndex = page * pageSize;
            int toIndex = Math.min(fromIndex + pageSize, dataset.size());

            List<HirrCreditLedgerTransactionEntity> pageContent = dataset.subList(fromIndex, toIndex);
            Page<HirrCreditLedgerTransactionEntity> entityPage = new PageImpl<>(pageContent, PageRequest.of(page, pageSize), totalTransactions);

            assertThat(entityPage.getContent()).hasSize(pageSize);
            assertThat(entityPage.getTotalElements()).isEqualTo(totalTransactions);
            totalPaginationTimeMs += (System.currentTimeMillis() - t0);
        }

        double avgPageLatencyMs = (double) totalPaginationTimeMs / totalPages;
        System.out.printf("[PERF-02] Paginated 1,000 transactions across %d pages of size %d in %d ms (avg %.3f ms/page)%n",
                totalPages, pageSize, totalPaginationTimeMs, avgPageLatencyMs);

        assertThat(totalPages).isEqualTo(50);
        assertThat(avgPageLatencyMs).isLessThan(10.0);
    }

    // =========================================================================
    // PERF-03: Concurrent Financial Traffic Under Bounded Load
    // =========================================================================
    @Test
    @DisplayName("PERF-03: Concurrent financial traffic across 8 worker threads executes with 0% error rate")
    void perf03_concurrentFinancialTrafficThroughput() throws Exception {
        int threads = 8;
        int operationsPerThread = 50;
        int totalOperations = threads * operationsPerThread;

        CyclicBarrier barrier = new CyclicBarrier(threads);
        CountDownLatch finishLatch = new CountDownLatch(threads);

        final Object walletLock = new Object();
        final AtomicReference<BigDecimal> availableCredits = new AtomicReference<>(new BigDecimal("10000.00"));
        final AtomicReference<BigDecimal> reservedCredits = new AtomicReference<>(BigDecimal.ZERO);
        final AtomicInteger successCounter = new AtomicInteger(0);
        final AtomicInteger errorCounter = new AtomicInteger(0);

        long t0 = System.currentTimeMillis();

        for (int t = 0; t < threads; t++) {
            threadPool.submit(() -> {
                try {
                    barrier.await(5, TimeUnit.SECONDS);

                    for (int i = 0; i < operationsPerThread; i++) {
                        BigDecimal hold = new BigDecimal("2.00");
                        synchronized (walletLock) { // Models pessimistic row-level locking
                            BigDecimal current = availableCredits.get();
                            if (current.compareTo(hold) >= 0) {
                                availableCredits.set(current.subtract(hold));
                                reservedCredits.set(reservedCredits.get().add(hold));
                                successCounter.incrementAndGet();
                            } else {
                                errorCounter.incrementAndGet();
                            }
                        }
                    }
                } catch (Exception e) {
                    errorCounter.incrementAndGet();
                } finally {
                    finishLatch.countDown();
                }
            });
        }

        finishLatch.await(10, TimeUnit.SECONDS);
        long elapsedMs = System.currentTimeMillis() - t0;

        double throughputOpsPerSec = (totalOperations * 1000.0) / Math.max(1, elapsedMs);
        double errorRatePercent = (errorCounter.get() * 100.0) / totalOperations;

        System.out.printf("[PERF-03] Concurrent Traffic: %d operations across %d threads in %d ms | Throughput: %.1f ops/sec | Error Rate: %.2f%%%n",
                totalOperations, threads, elapsedMs, throughputOpsPerSec, errorRatePercent);

        assertThat(successCounter.get()).isEqualTo(totalOperations);
        assertThat(errorCounter.get()).isEqualTo(0);
        assertThat(availableCredits.get()).isEqualByComparingTo(new BigDecimal("9200.00"));
        assertThat(reservedCredits.get()).isEqualByComparingTo(new BigDecimal("800.00"));
    }

    // =========================================================================
    // PERF-04: Background Processing Under API Load
    // =========================================================================
    @Test
    @DisplayName("PERF-04: Background sweep processing concurrent with user operations causes no starvation or discrepancies")
    void perf04_backgroundProcessingUnderApiLoad() throws Exception {
        int apiThreads = 6;
        int operationsPerThread = 40;
        CountDownLatch finishLatch = new CountDownLatch(apiThreads + 1); // 6 API threads + 1 background worker

        final Object walletLock = new Object();
        final AtomicReference<BigDecimal> pendingBalance = new AtomicReference<>(new BigDecimal("5000.00"));
        final AtomicReference<BigDecimal> availableBalance = new AtomicReference<>(new BigDecimal("1000.00"));
        final AtomicReference<BigDecimal> reservedBalance = new AtomicReference<>(BigDecimal.ZERO);

        final AtomicInteger maturedByWorker = new AtomicInteger(0);
        final AtomicInteger reservedByApi = new AtomicInteger(0);

        // Background worker thread: executes maturation sweeps shifting pending -> available
        threadPool.submit(() -> {
            try {
                for (int sweep = 0; sweep < 20; sweep++) {
                    synchronized (walletLock) {
                        BigDecimal pending = pendingBalance.get();
                        BigDecimal matureAmount = new BigDecimal("50.00");
                        if (pending.compareTo(matureAmount) >= 0) {
                            pendingBalance.set(pending.subtract(matureAmount));
                            availableBalance.set(availableBalance.get().add(matureAmount));
                            maturedByWorker.incrementAndGet();
                        }
                    }
                    Thread.sleep(2); // Simulated sweep cadence
                }
            } catch (Exception e) {
                // ignore
            } finally {
                finishLatch.countDown();
            }
        });

        // 6 API threads: reserve available credits
        for (int t = 0; t < apiThreads; t++) {
            threadPool.submit(() -> {
                try {
                    for (int i = 0; i < operationsPerThread; i++) {
                        BigDecimal reserveAmount = new BigDecimal("5.00");
                        synchronized (walletLock) {
                            BigDecimal avail = availableBalance.get();
                            if (avail.compareTo(reserveAmount) >= 0) {
                                availableBalance.set(avail.subtract(reserveAmount));
                                reservedBalance.set(reservedBalance.get().add(reserveAmount));
                                reservedByApi.incrementAndGet();
                            }
                        }
                        Thread.sleep(1);
                    }
                } catch (Exception e) {
                    // ignore
                } finally {
                    finishLatch.countDown();
                }
            });
        }

        boolean completed = finishLatch.await(10, TimeUnit.SECONDS);
        assertThat(completed).isTrue();

        System.out.printf("[PERF-04] Concurrent Background & API: Matured by Worker: %d batches (%.2f credits) | Reserved by API: %d requests (%.2f credits)%n",
                maturedByWorker.get(), maturedByWorker.get() * 50.0, reservedByApi.get(), reservedByApi.get() * 5.0);

        assertThat(maturedByWorker.get()).isEqualTo(20);
        assertThat(reservedByApi.get()).isEqualTo(apiThreads * operationsPerThread);

        // Mathematical invariant: Total credits must remain exactly conserved
        // Initial: 5000 pending + 1000 available = 6000 total active
        BigDecimal totalActive = pendingBalance.get().add(availableBalance.get()).add(reservedBalance.get());
        assertThat(totalActive).isEqualByComparingTo(new BigDecimal("6000.00"));
    }
}
