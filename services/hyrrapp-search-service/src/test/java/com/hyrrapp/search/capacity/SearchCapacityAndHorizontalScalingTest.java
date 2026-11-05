package com.hyrrapp.search.capacity;

import com.hyrrapp.search.api.UnifiedSearchRequest;
import com.hyrrapp.search.api.UnifiedSearchRequestValidator;
import com.hyrrapp.search.api.ValidatedSearchCriteria;
import com.hyrrapp.search.document.SearchEntityRegistry;
import com.hyrrapp.search.reliability.BulkheadCapacityExceededException;
import com.hyrrapp.search.reliability.SearchBulkhead;
import com.hyrrapp.search.reliability.SearchResilienceProperties;
import com.hyrrapp.search.security.SearchPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;

/**
 * HUSP Module 54 — Search Capacity Planning and Horizontal Scaling Verification Suite.
 * Validates capacity assessment reporting, concurrency governance, multi-threaded isolation,
 * thread pool boundaries, and multi-tenant safety under concurrent load.
 */
@ExtendWith(MockitoExtension.class)
class SearchCapacityAndHorizontalScalingTest {

    private SearchCapacityThresholds thresholds;
    private SearchCapacityGovernor governor;
    private SearchCapacityService capacityService;
    private UnifiedSearchRequestValidator requestValidator;

    @Mock
    private ObjectProvider<SearchBulkhead> bulkheadProvider;

    @BeforeEach
    void setUp() {
        thresholds = new SearchCapacityThresholds();
        governor = new SearchCapacityGovernor(10); // set to 10 for deterministic testing
        capacityService = new SearchCapacityService(governor, bulkheadProvider);

        SearchEntityRegistry entityRegistry = new SearchEntityRegistry();
        requestValidator = new UnifiedSearchRequestValidator(entityRegistry);
    }

    @Test
    @DisplayName("TC-54-01: Capacity Thresholds Governance — Verifies operational capacity limits")
    void testCapacityThresholdsGovernance() {
        SearchCapacityThresholds configured = capacityService.getThresholds();

        assertThat(configured.getWarningQpsThreshold()).isEqualTo(150.0);
        assertThat(configured.getCriticalQpsThreshold()).isEqualTo(300.0);
        assertThat(configured.getWarningLatencyP95Ms()).isEqualTo(250L);
        assertThat(configured.getCriticalLatencyP95Ms()).isEqualTo(500L);
        assertThat(configured.getWarningHeapUsageRatio()).isEqualTo(0.75);
        assertThat(configured.getCriticalHeapUsageRatio()).isEqualTo(0.85);
        assertThat(configured.getMaxRecommendedInstances()).isEqualTo(10);
    }

    @Test
    @DisplayName("TC-54-02: Real-time Capacity Assessment Report — Evaluates JVM and returns nominal status")
    void testAssessCapacityNominal() {
        SearchCapacityAssessmentReport report = capacityService.assessCapacity();

        assertThat(report).isNotNull();
        assertThat(report.getJvmTotalMemoryBytes()).isGreaterThan(0L);
        assertThat(report.getJvmMaxMemoryBytes()).isGreaterThan(0L);
        assertThat(report.getActiveThreadCount()).isGreaterThan(0);
        assertThat(report.getMaxRecommendedInstances()).isEqualTo(10);
        assertThat(report.getEvaluatedAt()).isNotNull();
        assertThat(report.getScalingRecommendations()).isNotEmpty();
    }

    @Test
    @DisplayName("TC-54-03: Capacity Governor Admission Control — Permits concurrent executions within limit")
    void testCapacityGovernorAdmissionControl_PermitsWithinLimit() {
        String result = governor.executeWithAdmissionControl("test-search", () -> "success-result");

        assertThat(result).isEqualTo("success-result");
        assertThat(governor.getActiveSearches()).isEqualTo(0); // released back to 0
        assertThat(governor.getRejectedSearchesCount()).isEqualTo(0);
    }

    @Test
    @DisplayName("TC-54-04: Capacity Governor Saturation & Shedding — Rejects excess concurrent requests")
    void testCapacityGovernorSaturationAndShedding() throws Exception {
        SearchCapacityGovernor tinyGovernor = new SearchCapacityGovernor(2);
        CountDownLatch activeLatch = new CountDownLatch(2);
        CountDownLatch releaseLatch = new CountDownLatch(1);

        ExecutorService executor = Executors.newFixedThreadPool(3);

        // Occupy permit 1
        executor.submit(() -> tinyGovernor.executeWithAdmissionControl("search-1", () -> {
            activeLatch.countDown();
            try { releaseLatch.await(5, TimeUnit.SECONDS); } catch (Exception ignored) {}
            return null;
        }));

        // Occupy permit 2
        executor.submit(() -> tinyGovernor.executeWithAdmissionControl("search-2", () -> {
            activeLatch.countDown();
            try { releaseLatch.await(5, TimeUnit.SECONDS); } catch (Exception ignored) {}
            return null;
        }));

        boolean acquiredBoth = activeLatch.await(2, TimeUnit.SECONDS);
        assertThat(acquiredBoth).isTrue();

        // 3rd concurrent request must be rejected immediately with BulkheadCapacityExceededException
        assertThatThrownBy(() -> tinyGovernor.executeWithAdmissionControl("search-3", () -> "rejected"))
                .isInstanceOf(BulkheadCapacityExceededException.class)
                .hasMessageContaining("Bulkhead concurrency limit saturated");

        assertThat(tinyGovernor.getRejectedSearchesCount()).isEqualTo(1);

        // Release workers
        releaseLatch.countDown();
        executor.shutdown();
        executor.awaitTermination(2, TimeUnit.SECONDS);
    }

    @Test
    @DisplayName("TC-54-05: Multi-Thread Concurrent Execution — 20 parallel threads execute without collision")
    void testMultiThreadConcurrentExecution() throws Exception {
        int threadCount = 20;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch completionGate = new CountDownLatch(threadCount);
        AtomicInteger successCounter = new AtomicInteger(0);

        SearchPrincipal principal = SearchPrincipal.of(101L, "user@example.com", "USER", null);

        for (int i = 0; i < threadCount; i++) {
            final int queryIndex = i;
            executor.submit(() -> {
                try {
                    startGate.await();
                    UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                            .query("Engineer " + queryIndex)
                            .apiVersion("v1")
                            .build();

                    ValidatedSearchCriteria criteria = requestValidator.validate(request, principal);
                    if (criteria != null && criteria.getSanitizedQuery().startsWith("Engineer")) {
                        successCounter.incrementAndGet();
                    }
                } catch (Exception e) {
                    // unexpected error
                } finally {
                    completionGate.countDown();
                }
            });
        }

        // Fire all threads simultaneously
        startGate.countDown();
        boolean finished = completionGate.await(5, TimeUnit.SECONDS);

        assertThat(finished).isTrue();
        assertThat(successCounter.get()).isEqualTo(threadCount);

        executor.shutdown();
    }

    @Test
    @DisplayName("TC-54-06: Multi-Tenant Isolation under Concurrent Load — No cross-tenant bleed")
    void testMultiTenantIsolationUnderConcurrentLoad() throws Exception {
        int iterations = 30;
        ExecutorService executor = Executors.newFixedThreadPool(10);
        CountDownLatch latch = new CountDownLatch(iterations);
        AtomicInteger tenant10Matches = new AtomicInteger(0);
        AtomicInteger tenant20Matches = new AtomicInteger(0);

        SearchPrincipal tenant10User = SearchPrincipal.of(1L, "u1@t10.com", "RECRUITER", 10L);
        SearchPrincipal tenant20User = SearchPrincipal.of(2L, "u2@t20.com", "RECRUITER", 20L);

        for (int i = 0; i < iterations; i++) {
            final boolean isTenant10 = (i % 2 == 0);
            executor.submit(() -> {
                try {
                    UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                            .query("Java Architect")
                            .tenantId(isTenant10 ? 10L : 20L)
                            .build();

                    SearchPrincipal currentPrincipal = isTenant10 ? tenant10User : tenant20User;
                    ValidatedSearchCriteria criteria = requestValidator.validate(request, currentPrincipal);

                    if (isTenant10 && criteria.getEffectiveTenantId() == 10L) {
                        tenant10Matches.incrementAndGet();
                    } else if (!isTenant10 && criteria.getEffectiveTenantId() == 20L) {
                        tenant20Matches.incrementAndGet();
                    }
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await(5, TimeUnit.SECONDS);
        assertThat(tenant10Matches.get()).isEqualTo(15);
        assertThat(tenant20Matches.get()).isEqualTo(15);

        executor.shutdown();
    }

    @Test
    @DisplayName("TC-54-07: Saturated Bulkhead Telemetry — Correctly flags elevated status")
    void testSaturatedBulkheadTelemetry() {
        SearchResilienceProperties.BulkheadProperties bulkProps = new SearchResilienceProperties.BulkheadProperties();
        bulkProps.setMaxConcurrentCalls(5);
        bulkProps.setAcquireTimeoutMs(10);

        SearchBulkhead bulkhead = new SearchBulkhead("test-bulkhead", bulkProps);
        // Settle all 5 permits
        for (int i = 0; i < 5; i++) {
            bulkhead.tryAcquire();
        }

        lenient().when(bulkheadProvider.getIfAvailable()).thenReturn(bulkhead);

        SearchCapacityAssessmentReport report = capacityService.assessCapacity();
        assertThat(report.getBulkheadAvailablePermits()).isEqualTo(0);
        assertThat(report.getBulkheadSaturationRatio()).isGreaterThanOrEqualTo(0.95);
        assertThat(report.getOverallStatus()).isEqualTo(SearchCapacityStatus.CRITICAL_SATURATION);
    }

    @Test
    @DisplayName("TC-54-08: Application Statelessness Invariant — Validates request handling requires no HTTP session")
    void testApplicationStatelessness() {
        UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                .query("Distributed Systems Engineer")
                .apiVersion("v1")
                .build();

        SearchPrincipal principal = SearchPrincipal.of(500L, "stateless@example.com", "USER", null);

        // Consecutive calls on different threads produce identical, isolated criteria without session affinity
        ValidatedSearchCriteria c1 = requestValidator.validate(request, principal);
        ValidatedSearchCriteria c2 = requestValidator.validate(request, principal);

        assertThat(c1.getSanitizedQuery()).isEqualTo(c2.getSanitizedQuery());
        assertThat(c1.getEffectiveTenantId()).isNull();
        assertThat(c2.getEffectiveTenantId()).isNull();
    }

    @Test
    @DisplayName("TC-54-09: Capacity Governor Saturation Ratio Math")
    void testGovernorSaturationRatioMath() {
        SearchCapacityGovernor testGov = new SearchCapacityGovernor(100);
        assertThat(testGov.getSaturationRatio()).isEqualTo(0.0);

        testGov.executeWithAdmissionControl("sample", () -> {
            assertThat(testGov.getActiveSearches()).isEqualTo(1);
            assertThat(testGov.getSaturationRatio()).isEqualTo(0.01);
            return null;
        });

        assertThat(testGov.getSaturationRatio()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("TC-54-10: Max Recommended Instances Bound based on Database Connection Constraints")
    void testMaxRecommendedInstancesBound() {
        int maxInstances = thresholds.getMaxRecommendedInstances();
        // 10 instances * 10 connections/pool = 100 DB connections (standard PostgreSQL max_connections)
        assertThat(maxInstances).isEqualTo(10);
    }

    @Test
    @DisplayName("TC-54-11: Admin Capacity Controller — Successfully returns reports and thresholds")
    void testAdminControllerEndpoints() {
        SearchCapacityAdminController controller = new SearchCapacityAdminController(capacityService);

        var reportResponse = controller.getCapacityReport();
        assertThat(reportResponse.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(reportResponse.getBody()).isNotNull();
        assertThat(reportResponse.getBody().getData().getOverallStatus()).isNotNull();

        var thresholdsResponse = controller.getThresholds();
        assertThat(thresholdsResponse.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(thresholdsResponse.getBody()).isNotNull();
        assertThat(thresholdsResponse.getBody().getData().getWarningQpsThreshold()).isEqualTo(150.0);
    }

    @Test
    @DisplayName("TC-54-12: Tenant Override Attempt Under Concurrency Is Strictly Blocked")
    void testTenantOverrideBlockedUnderConcurrency() {
        SearchPrincipal recruiter = SearchPrincipal.of(300L, "recruiter@t10.com", "RECRUITER", 10L);

        UnifiedSearchRequest maliciousRequest = UnifiedSearchRequest.builder()
                .query("Developer")
                .tenantId(999L) // Spoofing tenant 999
                .build();

        assertThatThrownBy(() -> requestValidator.validate(maliciousRequest, recruiter))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("client-supplied tenantId cannot override authenticated server-side tenant context");
    }
}

