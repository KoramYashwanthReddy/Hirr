package com.hyrrapp.search.reliability;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.search.SearchServiceApplication;
import com.hyrrapp.search.api.*;
import com.hyrrapp.search.cache.SearchCacheService;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.ingestion.SearchIngestionMetrics;
import com.hyrrapp.search.ingestion.SearchIngestionResult;
import com.hyrrapp.search.ingestion.SearchIngestionWorker;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.normalization.NormalizedSearchQuery;
import com.hyrrapp.search.normalization.QueryNormalizationOutcome;
import com.hyrrapp.search.observability.SearchOperationMetrics;
import com.hyrrapp.search.orchestration.DomainExecutionState;
import com.hyrrapp.search.privacy.SearchDataDeletionService;
import com.hyrrapp.search.privacy.SearchTombstone;
import com.hyrrapp.search.privacy.SearchTombstoneRepository;
import com.hyrrapp.search.repository.JobSearchProjectionRepository;
import com.hyrrapp.search.retrieval.OpenSearchMultiFieldRetrievalEngine;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch._types.OpenSearchException;
import org.opensearch.client.opensearch.core.SearchRequest;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;

import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Module 48 — Search Failure Handling, Retry Policies, and Fault Isolation Automated Tests.
 *
 * <p>Validates:
 * 1. Scope A: Failure Inventory and Classification (transient vs permanent, retryable vs non-retryable).
 * 2. Scope B & K: Bounded Retry Policies, exponential backoff, jitter, budget deadlines, and retry storm prevention.
 * 3. Scope C: Bounded Timeout Management and budget cancellation.
 * 4. Scope D: Circuit Breaking and Bulkhead Concurrency Isolation.
 * 5. Scope E & G: Dependency Failure Isolation and Truthful Partial Results.
 * 6. Scope F: Cache Failure Non-Blocking Fallback.
 * 7. Scope I: Asynchronous Ingestion Reliability, poison-pill quarantine, and tombstone guards.
 * 8. Scope L: Observability, Error Categorization, and Privacy during Failures.
 */
@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 48 — Search Failure Handling, Retry Policies, and Fault Isolation Tests")
public class SearchFailureHandlingAndRetryTest {

    @Autowired
    private SearchFailureClassifier failureClassifier;

    @Autowired
    private SearchRetryExecutor retryExecutor;

    @Autowired
    private SearchCircuitBreaker openSearchCircuitBreaker;

    @Autowired
    private SearchBulkhead openSearchBulkhead;

    @Autowired
    private SearchOperationMetrics metrics;

    @Autowired
    private DefaultUnifiedSearchExecutionAdapter unifiedSearchAdapter;

    @Autowired
    private OpenSearchMultiFieldRetrievalEngine retrievalEngine;

    @Autowired
    private JobSearchProjectionRepository jobRepository;

    @Autowired
    private SearchTombstoneRepository tombstoneRepository;

    @Autowired
    private SearchCacheService cacheService;

    @Autowired
    private SearchIngestionWorker ingestionWorker;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        metrics.resetLocalCounters();
        openSearchCircuitBreaker.reset();
        cacheService.clearAll();
        jobRepository.deleteAll();
        tombstoneRepository.deleteAll();
        retrievalEngine.setClientOverride(null);

        // Seed baseline entity for local search fallback verification
        jobRepository.save(JobSearchProjection.builder()
                .id(801L)
                .title("Reliability Architect")
                .description("Expert in circuit breakers, retry policies, and fault isolation")
                .department("Platform Reliability")
                .companyName("Hyrr Reliability Corp")
                .companyId(10L)
                .status("ACTIVE")
                .location("Remote")
                .workMode("REMOTE")
                .employmentType("FULL_TIME")
                .experienceLevel("STAFF")
                .skills("Java 21, Distributed Systems, SRE")
                .salaryMin(180000)
                .salaryMax(240000)
                .currency("USD")
                .postedAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build());
    }

    // =========================================================================
    // Scope A: Failure Inventory and Classification Tests
    // =========================================================================

    @Test
    @DisplayName("Classification: Transient network timeout is retryable with HTTP 503")
    void testTransientNetworkTimeoutClassification() {
        SocketTimeoutException socketTimeout = new SocketTimeoutException("Read timed out");
        SearchFailureCategory category = failureClassifier.classify(socketTimeout);

        assertThat(category).isEqualTo(SearchFailureCategory.TRANSIENT_NETWORK_TIMEOUT);
        assertThat(category.isRetryable()).isTrue();
        assertThat(category.isPermanent()).isFalse();
        assertThat(category.getHttpStatus()).isEqualTo(503);
        assertThat(category.getMetricsCategory()).isEqualTo("timeout");
    }

    @Test
    @DisplayName("Classification: Transient connection refused is retryable with backoff")
    void testTransientConnectionRefusedClassification() {
        ConnectException connectEx = new ConnectException("Connection refused to opensearch:9200");
        SearchFailureCategory category = failureClassifier.classify(connectEx);

        assertThat(category).isEqualTo(SearchFailureCategory.TRANSIENT_CONNECTION_REFUSED);
        assertThat(category.isRetryable()).isTrue();
        assertThat(category.isPermanent()).isFalse();
        assertThat(category.getHttpStatus()).isEqualTo(503);
    }

    @Test
    @DisplayName("Classification: Permanent validation errors are NEVER retryable and return HTTP 400")
    void testPermanentValidationErrorsClassification() {
        SearchRequestValidationException validationEx = new SearchRequestValidationException("query", "Query too short");
        BadRequestException badRequestEx = new BadRequestException("Malformed query parameter");
        IllegalArgumentException illegalArgEx = new IllegalArgumentException("Invalid sort key");

        assertThat(failureClassifier.classify(validationEx)).isEqualTo(SearchFailureCategory.PERMANENT_VALIDATION_ERROR);
        assertThat(failureClassifier.classify(badRequestEx)).isEqualTo(SearchFailureCategory.PERMANENT_VALIDATION_ERROR);
        assertThat(failureClassifier.classify(illegalArgEx)).isEqualTo(SearchFailureCategory.PERMANENT_VALIDATION_ERROR);

        assertThat(failureClassifier.isRetryable(validationEx)).isFalse();
        assertThat(failureClassifier.isPermanent(validationEx)).isTrue();
        assertThat(failureClassifier.classify(validationEx).getHttpStatus()).isEqualTo(400);
    }

    @Test
    @DisplayName("Classification: Permanent authorization denials are NEVER retryable and return HTTP 403")
    void testPermanentAuthorizationDenialsClassification() {
        AccessDeniedException accessDenied = new AccessDeniedException("User lacks candidate search permissions");

        SearchFailureCategory category = failureClassifier.classify(accessDenied);
        assertThat(category).isEqualTo(SearchFailureCategory.PERMANENT_AUTHORIZATION_DENIED);
        assertThat(category.isRetryable()).isFalse();
        assertThat(category.isPermanent()).isTrue();
        assertThat(category.getHttpStatus()).isEqualTo(403);
    }

    @Test
    @DisplayName("Classification: CircuitBreakerOpenException maps to fast-fail CIRCUIT_BREAKER_OPEN")
    void testCircuitBreakerOpenClassification() {
        CircuitBreakerOpenException cbEx = new CircuitBreakerOpenException("opensearch");

        SearchFailureCategory category = failureClassifier.classify(cbEx);
        assertThat(category).isEqualTo(SearchFailureCategory.CIRCUIT_BREAKER_OPEN);
        assertThat(category.isRetryable()).isFalse();
        assertThat(category.getHttpStatus()).isEqualTo(503);
    }

    @Test
    @DisplayName("Classification: BulkheadCapacityExceededException maps to fast-fail BULKHEAD_CAPACITY_EXCEEDED")
    void testBulkheadCapacityExceededClassification() {
        BulkheadCapacityExceededException bhEx = new BulkheadCapacityExceededException("opensearch");

        SearchFailureCategory category = failureClassifier.classify(bhEx);
        assertThat(category).isEqualTo(SearchFailureCategory.BULKHEAD_CAPACITY_EXCEEDED);
        assertThat(category.isRetryable()).isFalse();
        assertThat(category.getHttpStatus()).isEqualTo(503);
    }

    // =========================================================================
    // Scope B & K: Bounded Retry Policies, Backoff, Jitter & Storm Prevention
    // =========================================================================

    @Test
    @DisplayName("Retry Policy: Calculates bounded exponential backoff with randomized jitter")
    void testBoundedRetryPolicyExponentialBackoffAndJitter() {
        BoundedRetryPolicy policy = BoundedRetryPolicy.builder()
                .maxAttempts(3)
                .initialBackoffMs(50L)
                .maxBackoffMs(500L)
                .backoffMultiplier(2.0)
                .jitterFactor(0.20)
                .totalBudgetMs(2000L)
                .build();

        // Attempt 1: base = 50ms, jitter +/- 20% -> [40ms, 60ms]
        for (int i = 0; i < 10; i++) {
            long delay = policy.calculateBackoffMs(1);
            assertThat(delay).isBetween(39L, 61L);
        }

        // Attempt 2: base = 100ms, jitter +/- 20% -> [80ms, 120ms]
        for (int i = 0; i < 10; i++) {
            long delay = policy.calculateBackoffMs(2);
            assertThat(delay).isBetween(79L, 121L);
        }

        // Attempt 10: clamped to maxBackoffMs = 500ms
        long highAttemptDelay = policy.calculateBackoffMs(10);
        assertThat(highAttemptDelay).isLessThanOrEqualTo(500L);
    }

    @Test
    @DisplayName("Retry Policy: Enforces max attempts and total budget ceilings")
    void testRetryPolicyBudgetAndAttemptCeilings() {
        BoundedRetryPolicy policy = BoundedRetryPolicy.builder()
                .maxAttempts(3)
                .initialBackoffMs(100L)
                .totalBudgetMs(500L)
                .build();

        // Within limits: attempt 1 with 100ms elapsed
        assertThat(policy.canRetry(1, 100L)).isTrue();

        // Attempt ceiling reached: attempt 3 cannot retry when maxAttempts=3
        assertThat(policy.canRetry(3, 100L)).isFalse();

        // Cumulative deadline exceeded: 450ms elapsed, next backoff ~200ms exceeds 500ms budget
        assertThat(policy.canRetry(2, 450L)).isFalse();
    }

    @Test
    @DisplayName("Retry Executor: Never retries permanent validation or authorization errors")
    void testRetryExecutorNonRetryInvariant() {
        AtomicInteger invocationCount = new AtomicInteger(0);

        assertThatThrownBy(() -> retryExecutor.execute("validation_test", () -> {
            invocationCount.incrementAndGet();
            throw new SearchRequestValidationException("query", "Malformed query term");
        })).isInstanceOf(SearchRequestValidationException.class);

        // Invariant: executed exactly ONCE, zero blind retries
        assertThat(invocationCount.get()).isEqualTo(1);

        invocationCount.set(0);
        assertThatThrownBy(() -> retryExecutor.execute("auth_test", () -> {
            invocationCount.incrementAndGet();
            throw new AccessDeniedException("Unauthorized search scope");
        })).isInstanceOf(AccessDeniedException.class);

        // Invariant: executed exactly ONCE, zero blind retries
        assertThat(invocationCount.get()).isEqualTo(1);
    }

    @Test
    @DisplayName("Retry Executor: Retries transient SocketTimeoutException and recovers on subsequent attempt")
    void testRetryExecutorTransientSuccessOnRetry() {
        AtomicInteger invocationCount = new AtomicInteger(0);

        BoundedRetryPolicy fastPolicy = BoundedRetryPolicy.builder()
                .maxAttempts(3)
                .initialBackoffMs(5L)
                .maxBackoffMs(20L)
                .totalBudgetMs(500L)
                .build();

        String result = retryExecutor.execute("test_recovery", fastPolicy, () -> {
            int current = invocationCount.incrementAndGet();
            if (current == 1) {
                sneakyThrow(new SocketTimeoutException("Read timed out"));
            }
            return "recovered_data";
        });

        assertThat(result).isEqualTo("recovered_data");
        assertThat(invocationCount.get()).isEqualTo(2);
        assertThat(metrics.getLocalCount("retries.all.retry")).isGreaterThanOrEqualTo(1L);
        assertThat(metrics.getLocalCount("retries.all.success")).isGreaterThanOrEqualTo(1L);
    }

    @Test
    @DisplayName("Retry Executor: Exhausts retries on persistent timeout and records retry_exhausted metric")
    void testRetryExecutorExhaustionOnPersistentFailure() {
        AtomicInteger invocationCount = new AtomicInteger(0);

        BoundedRetryPolicy fastPolicy = BoundedRetryPolicy.builder()
                .maxAttempts(3)
                .initialBackoffMs(5L)
                .maxBackoffMs(15L)
                .totalBudgetMs(200L)
                .build();

        assertThatThrownBy(() -> retryExecutor.execute("persistent_timeout", fastPolicy, () -> {
            invocationCount.incrementAndGet();
            sneakyThrow(new SocketTimeoutException("Connection reset by peer"));
            return null;
        })).isInstanceOf(SocketTimeoutException.class);

        assertThat(invocationCount.get()).isEqualTo(3);
        assertThat(metrics.getLocalCount("errors.retry_exhausted")).isGreaterThanOrEqualTo(1L);
    }

    // =========================================================================
    // Scope D: Circuit Breaking and Bulkhead Concurrency Isolation
    // =========================================================================

    @Test
    @DisplayName("Circuit Breaker: CLOSED -> OPEN on consecutive failures, then fast-fails calls")
    void testCircuitBreakerTrippingAndFastFail() {
        SearchResilienceProperties.CircuitBreakerProperties cbProps = new SearchResilienceProperties.CircuitBreakerProperties();
        cbProps.setEnabled(true);
        cbProps.setConsecutiveFailureThreshold(3);
        cbProps.setResetTimeoutMs(5000L);

        SearchCircuitBreaker cb = new SearchCircuitBreaker("test-cb", cbProps, failureClassifier, null);
        assertThat(cb.getState()).isEqualTo(CircuitBreakerState.CLOSED);
        assertThat(cb.allowExecution()).isTrue();

        // 2 failures do not trip
        cb.recordFailure(new SocketTimeoutException("Timeout 1"));
        cb.recordFailure(new SocketTimeoutException("Timeout 2"));
        assertThat(cb.getState()).isEqualTo(CircuitBreakerState.CLOSED);
        assertThat(cb.allowExecution()).isTrue();

        // 3rd consecutive failure trips to OPEN
        cb.recordFailure(new SocketTimeoutException("Timeout 3"));
        assertThat(cb.getState()).isEqualTo(CircuitBreakerState.OPEN);

        // Immediate subsequent calls fail fast without hitting downstream
        assertThat(cb.allowExecution()).isFalse();
    }

    @Test
    @DisplayName("Circuit Breaker: Client errors (400, 403) NEVER count as circuit failures")
    void testCircuitBreakerIgnoresClientErrors() {
        SearchResilienceProperties.CircuitBreakerProperties cbProps = new SearchResilienceProperties.CircuitBreakerProperties();
        cbProps.setEnabled(true);
        cbProps.setConsecutiveFailureThreshold(2);

        SearchCircuitBreaker cb = new SearchCircuitBreaker("test-cb-client-err", cbProps, failureClassifier, null);

        // 5 client errors in a row must not trip the circuit
        for (int i = 0; i < 5; i++) {
            cb.recordFailure(new SearchRequestValidationException("query", "Client error " + i));
            cb.recordFailure(new AccessDeniedException("Forbidden " + i));
        }

        assertThat(cb.getState()).isEqualTo(CircuitBreakerState.CLOSED);
        assertThat(cb.allowExecution()).isTrue();
    }

    @Test
    @DisplayName("Circuit Breaker: Recovers from OPEN to HALF_OPEN after reset timeout and closes on successful canary probes")
    void testCircuitBreakerHalfOpenRecovery() throws Exception {
        SearchResilienceProperties.CircuitBreakerProperties cbProps = new SearchResilienceProperties.CircuitBreakerProperties();
        cbProps.setEnabled(true);
        cbProps.setConsecutiveFailureThreshold(2);
        cbProps.setResetTimeoutMs(50L); // 50ms cool-down for fast test
        cbProps.setHalfOpenPermittedCalls(2);

        SearchCircuitBreaker cb = new SearchCircuitBreaker("test-recovery-cb", cbProps, failureClassifier, null);

        cb.recordFailure(new SocketTimeoutException("Failure 1"));
        cb.recordFailure(new SocketTimeoutException("Failure 2"));
        assertThat(cb.getState()).isEqualTo(CircuitBreakerState.OPEN);

        // Wait for reset timeout cool-down
        Thread.sleep(60L);

        // Next call transitions to HALF_OPEN and allows probe call
        assertThat(cb.allowExecution()).isTrue();
        assertThat(cb.getState()).isEqualTo(CircuitBreakerState.HALF_OPEN);

        // 2 successful probes in HALF_OPEN close the circuit
        cb.recordSuccess();
        cb.recordSuccess();

        assertThat(cb.getState()).isEqualTo(CircuitBreakerState.CLOSED);
        assertThat(cb.allowExecution()).isTrue();
    }

    @Test
    @DisplayName("Bulkhead: Enforces concurrency limit and rejects calls when capacity is exhausted")
    void testBulkheadConcurrencyLimitAndRejection() {
        SearchResilienceProperties.BulkheadProperties bhProps = new SearchResilienceProperties.BulkheadProperties();
        bhProps.setEnabled(true);
        bhProps.setMaxConcurrentCalls(2);
        bhProps.setAcquireTimeoutMs(10L);

        SearchBulkhead bulkhead = new SearchBulkhead("test-bh", bhProps, null);
        assertThat(bulkhead.getAvailablePermits()).isEqualTo(2);

        // Acquire permit 1 and 2
        assertThat(bulkhead.tryAcquire()).isTrue();
        assertThat(bulkhead.tryAcquire()).isTrue();
        assertThat(bulkhead.getAvailablePermits()).isEqualTo(0);

        // Permit 3 is rejected
        assertThat(bulkhead.tryAcquire()).isFalse();

        // Release permit 1 -> permit 3 can now be acquired
        bulkhead.release();
        assertThat(bulkhead.getAvailablePermits()).isEqualTo(1);
        assertThat(bulkhead.tryAcquire()).isTrue();

        // Cleanup
        bulkhead.release();
        bulkhead.release();
    }

    // =========================================================================
    // Scope E & G: Dependency Failure Isolation and Unified Search Partial Success
    // =========================================================================

    @Test
    @DisplayName("Fault Isolation: Cross-domain search continues operating and returns PARTIAL_SUCCESS when one domain fails")
    void testCrossDomainSearchPartialSuccessIsolation() {
        NormalizedSearchQuery norm = NormalizedSearchQuery.builder()
                .canonicalDisplayQuery("Reliability")
                .normalizedMatchingQuery("reliability")
                .asciiFoldedQuery("reliability")
                .tokens(List.of("reliability"))
                .characterLength(11)
                .tokenCount(1)
                .outcome(QueryNormalizationOutcome.NORMALIZED)
                .build();

        com.hyrrapp.search.security.SearchPrincipal recruiterPrincipal =
                com.hyrrapp.search.security.SearchPrincipal.of(1001L, "recruiter@company.com", "RECRUITER", 10L);

        ValidatedSearchCriteria criteria = ValidatedSearchCriteria.builder()
                .correlationId("test-partial-success-corr")
                .sanitizedQuery("Reliability")
                .normalizedQuery(norm)
                .entityTypes(List.of(SearchEntityType.JOB, SearchEntityType.DOCUMENT))
                .principal(recruiterPrincipal)
                .effectiveTenantId(10L)
                .page(0)
                .size(10)
                .sort("relevance")
                .build();

        // In test profile, JOB succeeds via LocalProjectionSearchEngine,
        // while DOCUMENT is unsupported by local projection engine (SKIPPED_UNSUPPORTED).
        UnifiedSearchResponse response = unifiedSearchAdapter.execute(criteria);

        assertThat(response).isNotNull();
        // Since JOB succeeded and DOCUMENT failed/skipped, response must truthfully report PARTIAL_SUCCESS
        assertThat(response.getExecutionStatus()).isEqualTo(SearchExecutionStatus.PARTIAL_SUCCESS);
        assertThat(response.getPartialResults()).isTrue();
        assertThat(response.getDomainOutcomes()).containsKey("job");
        assertThat(response.getDomainOutcomes().get("job").getState()).isEqualTo(DomainExecutionState.SUCCESS);
        assertThat(response.getDomainOutcomes()).containsKey("document");
        assertThat(response.getDomainOutcomes().get("document").getState()).isEqualTo(DomainExecutionState.SKIPPED_UNSUPPORTED);

        // Data from successful domain is fully returned
        assertThat(response.getCategories()).containsKey("jobs");
        assertThat(response.getCategories().get("jobs").getItems()).isNotEmpty();
    }

    @Test
    @DisplayName("Fault Isolation: OpenSearch engine circuit breaker rejection fast-fails cleanly")
    void testOpenSearchRetrievalCircuitBreakerRejection() {
        OpenSearchClient mockClient = mock(OpenSearchClient.class);
        retrievalEngine.setClientOverride(mockClient);

        // Trip the openSearchCircuitBreaker
        for (int i = 0; i < 5; i++) {
            openSearchCircuitBreaker.recordFailure(new SocketTimeoutException("Cluster node unreachable"));
        }
        assertThat(openSearchCircuitBreaker.getState()).isEqualTo(CircuitBreakerState.OPEN);

        NormalizedSearchQuery norm = NormalizedSearchQuery.builder()
                .canonicalDisplayQuery("Architect")
                .normalizedMatchingQuery("architect")
                .asciiFoldedQuery("architect")
                .tokens(List.of("architect"))
                .outcome(QueryNormalizationOutcome.NORMALIZED)
                .build();

        ValidatedSearchCriteria criteria = ValidatedSearchCriteria.builder()
                .correlationId("test-cb-open-corr")
                .sanitizedQuery("Architect")
                .normalizedQuery(norm)
                .entityTypes(List.of(SearchEntityType.JOB))
                .page(0)
                .size(10)
                .sort("relevance")
                .build();

        assertThatThrownBy(() -> retrievalEngine.retrieveDomain(SearchEntityType.JOB, criteria))
                .isInstanceOf(CircuitBreakerOpenException.class)
                .hasMessageContaining("currently OPEN");
    }

    // =========================================================================
    // Scope I: Kafka Ingestion Reliability, Poison-Pill Quarantine & Tombstones
    // =========================================================================

    @Test
    @DisplayName("Ingestion Reliability: Corrupted JSON is quarantined to DLT without throwing or crashing consumer")
    void testPoisonPillQuarantineToDeadLetterTopic() {
        String poisonJson = "{ malformed json: missing quotes and brackets ";

        ConsumerRecord<String, String> poisonRecord = new ConsumerRecord<>(
                "hyrrapp.search.cdc.jobs",
                0,
                101L,
                "corrupt-key-101",
                poisonJson
        );

        SearchIngestionResult result = ingestionWorker.processEvent(poisonRecord);

        // Invariant: gracefully quarantined to DLT, never throws unhandled exception
        assertThat(result).isEqualTo(SearchIngestionResult.FAILED_POISON_QUARANTINED);
    }

    @Test
    @DisplayName("Ingestion Reliability: Anti-resurrection tombstone suppresses deleted job re-indexing")
    void testAntiResurrectionTombstoneSuppressesReindexing() throws Exception {
        // Create authoritative tombstone for Job ID 999
        tombstoneRepository.save(SearchTombstone.builder()
                .entityType(SearchEntityType.JOB)
                .entityId(999L)
                .tenantId(10L)
                .aggregateVersion(5L)
                .reason("AUTHORITATIVE_PURGE")
                .deletedAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusDays(90))
                .build());

        String resurrectedJobEvent = """
                {
                    "eventId": "evt-resurrect-999",
                    "tenantId": "10",
                    "aggregateType": "JOB",
                    "aggregateId": "999",
                    "action": "UPDATED",
                    "aggregateVersion": 4,
                    "payload": {
                        "id": 999,
                        "title": "Zombie Job That Should Not Resurrect",
                        "status": "ACTIVE"
                    }
                }
                """;

        ConsumerRecord<String, String> record = new ConsumerRecord<>(
                "hyrrapp.search.cdc.jobs",
                0,
                202L,
                "job-999",
                resurrectedJobEvent
        );

        SearchIngestionResult result = ingestionWorker.processEvent(record);

        // Invariant: rejected as stale / tombstoned, never resurrects deleted entity
        assertThat(result).isEqualTo(SearchIngestionResult.SUCCESS_SKIPPED_DUPLICATE);
    }

    // =========================================================================
    // Scope L: Telemetry, Error Tag Bounds, and Privacy Verification
    // =========================================================================

    @Test
    @DisplayName("Observability: Error recording sanitizes tags to low-cardinality values with zero PII")
    void testObservabilityTagSanitizationAndZeroPii() {
        // Record categorized errors
        metrics.recordError("timeout", "jobs");
        metrics.recordError("circuit_open", "jobs");
        metrics.recordError("bulkhead_rejected", "jobs");

        assertThat(metrics.getLocalCount("errors.timeout")).isGreaterThanOrEqualTo(1L);
        assertThat(metrics.getLocalCount("errors.circuit_open")).isGreaterThanOrEqualTo(1L);
        assertThat(metrics.getLocalCount("errors.bulkhead_rejected")).isGreaterThanOrEqualTo(1L);

        // Attempting to record arbitrary high-cardinality or sensitive strings falls back safely
        metrics.recordError("sensitive_sql_exception_with_password", "arbitrary_user_query");
        assertThat(metrics.getLocalCount("errors.internal_error")).isGreaterThanOrEqualTo(1L);
    }

    @SuppressWarnings("unchecked")
    private static <E extends Throwable> void sneakyThrow(Throwable t) throws E {
        throw (E) t;
    }
}
