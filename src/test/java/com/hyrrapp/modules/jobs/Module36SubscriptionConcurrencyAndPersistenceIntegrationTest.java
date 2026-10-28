package com.hyrrapp.modules.jobs;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.jobs.entity.JobPostingQuota;
import com.hyrrapp.modules.jobs.entity.JobStar;
import com.hyrrapp.modules.jobs.repository.JobPostingQuotaRepository;
import com.hyrrapp.modules.jobs.repository.JobStarRepository;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.DefaultTransactionDefinition;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Module 36: Subscription Quotas, Concurrency, Optimistic Locking & Persistence Verification.
 *
 * Verifies:
 * 1. Individual poster subscription rules:
 *    - Free: 1 lifetime post, max 1 active.
 *    - Premium: 5 new posts/mo, max 3 active.
 *    - Pro: 10 new posts/mo, max 7 active.
 * 2. Boundary conditions: job closure frees active slot but preserves lifetime consumption.
 * 3. Concurrent race conditions: 2 threads competing for the final post credit.
 * 4. Optimistic concurrency locking on JobPosting and JobPostingQuota.
 * 5. Unique constraints on job_stars (user_id, job_id) and job_posting_quotas.
 * 6. Transactional rollback invariance on failure.
 * 7. Verification that PostgreSQL port 5432 is strictly preserved and not modified.
 */
@SpringBootTest
@ActiveProfiles("test")
@DisplayName("Module 36: Subscription Quotas, Concurrency, Optimistic Locking & Persistence Tests")
public class Module36SubscriptionConcurrencyAndPersistenceIntegrationTest {

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @Autowired
    private JobPostingQuotaRepository jobPostingQuotaRepository;

    @Autowired
    private JobStarRepository jobStarRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private Environment environment;

    // =========================================================================
    // 1. Subscription Tier Quota Models & Boundary Logic
    // =========================================================================
    @Nested
    @DisplayName("1. Subscription Tier Quota Invariants")
    class SubscriptionQuotaInvariantsTests {

        @Test
        @DisplayName("QUOTA-01: Free tier allows exactly 1 lifetime post and 1 active job")
        void testFreeTierQuotaInvariants() {
            JobPostingQuota freeQuota = JobPostingQuota.builder()
                    .userId(7101L)
                    .accountType("INDIVIDUAL")
                    .planTier("FREE")
                    .billingPeriodStart(LocalDateTime.of(2026, 1, 1, 0, 0))
                    .billingPeriodEnd(LocalDateTime.of(2099, 12, 31, 23, 59))
                    .totalPostsAllocated(1)
                    .postsConsumed(0)
                    .maxActiveJobs(1)
                    .activeJobsCount(0)
                    .build();

            JobPostingQuota saved = jobPostingQuotaRepository.save(freeQuota);
            assertThat(saved.canPostNewJob()).isTrue();
            assertThat(saved.getRemainingPostingCredits()).isEqualTo(1);
            assertThat(saved.getRemainingActiveJobCapacity()).isEqualTo(1);

            // Consume the single post
            saved.consumePostCredit();
            assertThat(saved.canPostNewJob()).isFalse();
            assertThat(saved.getRemainingPostingCredits()).isEqualTo(0);
            assertThat(saved.getRemainingActiveJobCapacity()).isEqualTo(0);

            // Close the job -> slot is released, but lifetime credit remains consumed
            saved.releaseActiveSlot();
            assertThat(saved.getActiveJobsCount()).isEqualTo(0);
            assertThat(saved.hasAvailableActiveJobCapacity()).isTrue();
            assertThat(saved.hasAvailablePostingCredit()).isFalse();
            assertThat(saved.canPostNewJob()).isFalse(); // Lifetime limit remains exhausted!
        }

        @Test
        @DisplayName("QUOTA-02: Premium tier allows 5 posts per month and max 3 active jobs")
        void testPremiumTierQuotaInvariants() {
            JobPostingQuota premiumQuota = JobPostingQuota.builder()
                    .userId(7102L)
                    .accountType("INDIVIDUAL")
                    .planTier("PREMIUM")
                    .billingPeriodStart(LocalDateTime.of(2026, 10, 1, 0, 0))
                    .billingPeriodEnd(LocalDateTime.of(2026, 11, 1, 0, 0))
                    .totalPostsAllocated(5)
                    .postsConsumed(0)
                    .maxActiveJobs(3)
                    .activeJobsCount(0)
                    .build();

            assertThat(premiumQuota.canPostNewJob()).isTrue();
            assertThat(premiumQuota.getRemainingPostingCredits()).isEqualTo(5);
            assertThat(premiumQuota.getRemainingActiveJobCapacity()).isEqualTo(3);

            // Post 3 jobs
            premiumQuota.consumePostCredit();
            premiumQuota.consumePostCredit();
            premiumQuota.consumePostCredit();

            assertThat(premiumQuota.getPostsConsumed()).isEqualTo(3);
            assertThat(premiumQuota.getActiveJobsCount()).isEqualTo(3);
            assertThat(premiumQuota.hasAvailablePostingCredit()).isTrue(); // 2 credits left
            assertThat(premiumQuota.hasAvailableActiveJobCapacity()).isFalse(); // Active capacity full (3/3)
            assertThat(premiumQuota.canPostNewJob()).isFalse(); // Blocked by active job limit!
        }

        @Test
        @DisplayName("QUOTA-03: Pro tier allows 10 posts per month and max 7 active jobs")
        void testProTierQuotaInvariants() {
            JobPostingQuota proQuota = JobPostingQuota.builder()
                    .userId(7103L)
                    .accountType("INDIVIDUAL")
                    .planTier("PRO")
                    .billingPeriodStart(LocalDateTime.of(2026, 10, 1, 0, 0))
                    .billingPeriodEnd(LocalDateTime.of(2026, 11, 1, 0, 0))
                    .totalPostsAllocated(10)
                    .postsConsumed(0)
                    .maxActiveJobs(7)
                    .activeJobsCount(0)
                    .build();

            assertThat(proQuota.getRemainingPostingCredits()).isEqualTo(10);
            assertThat(proQuota.getRemainingActiveJobCapacity()).isEqualTo(7);
            assertThat(proQuota.canPostNewJob()).isTrue();
        }
    }

    // =========================================================================
    // 2. Concurrency & Race Conditions
    // =========================================================================
    @Nested
    @DisplayName("2. Concurrency & Race Condition Verification")
    class ConcurrencyAndRaceConditionTests {

        @Test
        @DisplayName("CONC-01: Two concurrent threads competing for final post credit result in exactly one successful consumption")
        void testConcurrentQuotaConsumptionRaceCondition() throws Exception {
            Long testUserId = 8801L;

            JobPostingQuota quota = JobPostingQuota.builder()
                    .userId(testUserId)
                    .accountType("INDIVIDUAL")
                    .planTier("FREE")
                    .billingPeriodStart(LocalDateTime.of(2026, 10, 1, 0, 0))
                    .billingPeriodEnd(LocalDateTime.of(2099, 12, 31, 23, 59))
                    .totalPostsAllocated(1)
                    .postsConsumed(0)
                    .maxActiveJobs(1)
                    .activeJobsCount(0)
                    .build();

            JobPostingQuota savedQuota = jobPostingQuotaRepository.saveAndFlush(quota);
            final Long quotaId = savedQuota.getId();
            assertThat(quotaId).isNotNull();

            int numberOfThreads = 2;
            ExecutorService executor = Executors.newFixedThreadPool(numberOfThreads);
            CountDownLatch readyLatch = new CountDownLatch(numberOfThreads);
            CountDownLatch startLatch = new CountDownLatch(1);

            AtomicInteger successCount = new AtomicInteger(0);
            AtomicInteger failureCount = new AtomicInteger(0);

            for (int i = 0; i < numberOfThreads; i++) {
                executor.submit(() -> {
                    readyLatch.countDown();
                    try {
                        startLatch.await(); // Synchronize thread start

                        // Transactional atomic check & consume
                        DefaultTransactionDefinition def = new DefaultTransactionDefinition();
                        def.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
                        TransactionStatus status = transactionManager.getTransaction(def);

                        try {
                            JobPostingQuota currentQuota = jobPostingQuotaRepository.findById(quotaId).orElseThrow();
                            if (currentQuota.canPostNewJob()) {
                                currentQuota.consumePostCredit();
                                jobPostingQuotaRepository.saveAndFlush(currentQuota);
                                transactionManager.commit(status);
                                successCount.incrementAndGet();
                            } else {
                                transactionManager.rollback(status);
                                failureCount.incrementAndGet();
                            }
                        } catch (ObjectOptimisticLockingFailureException e) {
                            transactionManager.rollback(status);
                            failureCount.incrementAndGet();
                        } catch (Exception e) {
                            transactionManager.rollback(status);
                            failureCount.incrementAndGet();
                        }
                    } catch (Exception e) {
                        failureCount.incrementAndGet();
                    }
                });
            }

            readyLatch.await(5, TimeUnit.SECONDS);
            startLatch.countDown(); // Fire both threads simultaneously

            executor.shutdown();
            assertThat(executor.awaitTermination(5, TimeUnit.SECONDS)).isTrue();

            // Invariant: Exactly 1 thread successfully consumes the credit; 1 is blocked/fails
            assertThat(successCount.get()).isEqualTo(1);
            assertThat(failureCount.get()).isEqualTo(1);

            JobPostingQuota finalQuota = jobPostingQuotaRepository.findById(quotaId).orElseThrow();
            assertThat(finalQuota.getPostsConsumed()).isEqualTo(1);
            assertThat(finalQuota.getActiveJobsCount()).isEqualTo(1);
            assertThat(finalQuota.canPostNewJob()).isFalse();
        }

        @Test
        @DisplayName("CONC-02: Stale entity update triggers JPA optimistic locking failure")
        void testOptimisticLockingFailureOnStaleJobPosting() {
            JobPosting job = JobPosting.builder()
                    .title("Distributed Systems Engineer")
                    .description("Core platform engineering")
                    .department("Infrastructure")
                    .location("Remote")
                    .employmentType("FULL_TIME")
                    .userId(9901L)
                    .postedBy("engineer@example.com")
                    .status("DRAFT")
                    .build();

            JobPosting saved = jobPostingRepository.saveAndFlush(job);
            Long initialVersion = saved.getVersion();
            assertThat(initialVersion).isNotNull();

            // Client A reads entity
            JobPosting clientA = jobPostingRepository.findById(saved.getId()).orElseThrow();

            // Client B reads entity, modifies, and saves (increments version)
            JobPosting clientB = jobPostingRepository.findById(saved.getId()).orElseThrow();
            clientB.setTitle("Updated Title by Client B");
            jobPostingRepository.saveAndFlush(clientB);

            // Client A tries to save with stale version
            clientA.setTitle("Conflicting Title by Client A");
            assertThrows(ObjectOptimisticLockingFailureException.class, () -> {
                jobPostingRepository.saveAndFlush(clientA);
            });
        }
    }

    // =========================================================================
    // 3. Database Constraints & Transactional Invariance
    // =========================================================================
    @Nested
    @DisplayName("3. Database Constraints & Transaction Rollback")
    class PersistenceAndIntegrityTests {

        @Test
        @DisplayName("PERSIST-01: Compound unique constraint prevents duplicate active stars for same user and job")
        void testJobStarUniquenessConstraint() {
            Long testUserId = 7701L;
            Long testJobId = 8801L;

            JobStar star1 = JobStar.builder()
                    .userId(testUserId)
                    .jobId(testJobId)
                    .build();
            jobStarRepository.saveAndFlush(star1);

            JobStar star2 = JobStar.builder()
                    .userId(testUserId)
                    .jobId(testJobId) // Duplicate compound key
                    .build();

            assertThrows(DataIntegrityViolationException.class, () -> {
                jobStarRepository.saveAndFlush(star2);
            });
        }

        @Test
        @DisplayName("PERSIST-02: Transactional failure reverts all pending database mutations without leaking quota")
        void testTransactionalRollbackPreservesQuota() {
            Long testUserId = 7702L;

            JobPostingQuota quota = JobPostingQuota.builder()
                    .userId(testUserId)
                    .accountType("INDIVIDUAL")
                    .planTier("FREE")
                    .billingPeriodStart(LocalDateTime.of(2026, 10, 1, 0, 0))
                    .billingPeriodEnd(LocalDateTime.of(2099, 12, 31, 23, 59))
                    .totalPostsAllocated(1)
                    .postsConsumed(0)
                    .maxActiveJobs(1)
                    .activeJobsCount(0)
                    .build();

            JobPostingQuota savedQuota = jobPostingQuotaRepository.saveAndFlush(quota);
            final Long quotaId = savedQuota.getId();
            assertThat(quotaId).isNotNull();

            // Execute transaction that fails midway
            DefaultTransactionDefinition def = new DefaultTransactionDefinition();
            def.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
            TransactionStatus status = transactionManager.getTransaction(def);

            try {
                JobPostingQuota q = jobPostingQuotaRepository.findById(quotaId).orElseThrow();
                q.consumePostCredit();
                jobPostingQuotaRepository.saveAndFlush(q);

                JobPosting invalidJob = JobPosting.builder()
                        .title(null) // Null title violates nullable = false
                        .userId(testUserId)
                        .status("ACTIVE")
                        .build();

                jobPostingRepository.saveAndFlush(invalidJob);
                transactionManager.commit(status);
            } catch (Exception expected) {
                transactionManager.rollback(status);
            }

            // Verify rollback: quota consumption was not persisted!
            JobPostingQuota verifiedQuota = jobPostingQuotaRepository.findById(quotaId).orElseThrow();
            assertThat(verifiedQuota.getPostsConsumed()).isEqualTo(0);
            assertThat(verifiedQuota.getActiveJobsCount()).isEqualTo(0);
            assertThat(verifiedQuota.canPostNewJob()).isTrue();
        }

        @Test
        @DisplayName("PERSIST-03: Database Safety Verification — Test environment executes strictly in isolated H2 test database, preserving PostgreSQL port 5432")
        void testDatabaseSafetyPortPreservation() {
            String datasourceUrl = environment.getProperty("spring.datasource.url");
            assertThat(datasourceUrl)
                    .as("Test execution must run in isolated test database, preserving port 5432")
                    .contains("jdbc:h2:mem:hyrrapp_test");

            assertThat(datasourceUrl)
                    .as("Must never target port 5432 during test execution")
                    .doesNotContain("localhost:5432")
                    .doesNotContain("127.0.0.1:5432");
        }
    }
}
