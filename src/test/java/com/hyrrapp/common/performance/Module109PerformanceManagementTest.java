package com.hyrrapp.common.performance;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.performance.dto.*;
import com.hyrrapp.common.performance.entity.SupportConcurrencyLockEntity;
import com.hyrrapp.common.performance.entity.SupportPerformanceBenchmarkEntity;
import com.hyrrapp.common.performance.entity.SupportPerformanceSloEntity;
import com.hyrrapp.common.performance.repository.SupportConcurrencyLockRepository;
import com.hyrrapp.common.performance.repository.SupportPerformanceBenchmarkRepository;
import com.hyrrapp.common.performance.repository.SupportPerformanceSloRepository;
import com.hyrrapp.common.performance.service.impl.SupportPerformanceOptimizationServiceImpl;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.OffsetDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class Module109PerformanceManagementTest {

    @Mock
    private SupportPerformanceSloRepository sloRepository;

    @Mock
    private SupportPerformanceBenchmarkRepository benchmarkRepository;

    @Mock
    private SupportConcurrencyLockRepository concurrencyLockRepository;

    @Mock
    private ObjectProvider<MeterRegistry> meterRegistryProvider;

    private SupportPerformanceOptimizationServiceImpl performanceService;
    private SupportSecurityEvaluator securityEvaluator;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private UserPrincipal adminPrincipal;
    private UserPrincipal auditorPrincipal;
    private UserPrincipal agentPrincipal;

    @BeforeEach
    void setUp() {
        performanceService = new SupportPerformanceOptimizationServiceImpl(
                sloRepository,
                benchmarkRepository,
                concurrencyLockRepository,
                meterRegistryProvider,
                objectMapper
        );

        securityEvaluator = new SupportSecurityEvaluator(null);

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();

        auditorPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("auditor@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();

        agentPrincipal = UserPrincipal.builder()
                .id(3L)
                .email("agent@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AGENT")))
                .build();
    }

    @Test
    @DisplayName("INV-PERF-01: Percentile budget validation rejects targetP95 <= median or targetP99 <= targetP95")
    void testBoundedLatency_EnforcesPercentileBudget_RejectInvalidPercentiles() {
        CreatePerformanceSloRequest invalidRequest = CreatePerformanceSloRequest.builder()
                .sloId("SLO-INVALID-01")
                .endpointPattern("/api/v1/support/tickets")
                .operationCategory("INTERACTIVE_READ")
                .targetMedianMs(200)
                .targetP95Ms(150) // Invalid: P95 < median
                .targetP99Ms(300)
                .build();

        assertThrows(BadRequestException.class, () ->
                performanceService.createSlo(invalidRequest, "admin"));

        CreatePerformanceSloRequest invalidP99Request = CreatePerformanceSloRequest.builder()
                .sloId("SLO-INVALID-02")
                .endpointPattern("/api/v1/support/tickets")
                .operationCategory("INTERACTIVE_READ")
                .targetMedianMs(50)
                .targetP95Ms(200)
                .targetP99Ms(180) // Invalid: P99 < P95
                .build();

        assertThrows(BadRequestException.class, () ->
                performanceService.createSlo(invalidP99Request, "admin"));
    }

    @Test
    @DisplayName("INV-PERF-01: Percentile budget validation rejects zero or negative latency values")
    void testBoundedLatency_EnforcesPositivePercentiles() {
        CreatePerformanceSloRequest zeroRequest = CreatePerformanceSloRequest.builder()
                .sloId("SLO-ZERO")
                .endpointPattern("/api/v1/support/tickets")
                .operationCategory("INTERACTIVE_READ")
                .targetMedianMs(0)
                .targetP95Ms(100)
                .targetP99Ms(200)
                .build();

        assertThrows(BadRequestException.class, () ->
                performanceService.createSlo(zeroRequest, "admin"));
    }

    @Test
    @DisplayName("INV-PERF-01: Valid SLO creation persists entity and returns accurate DTO")
    void testSloLifecycle_CreateAndRetrieve() {
        CreatePerformanceSloRequest request = CreatePerformanceSloRequest.builder()
                .sloId("SLO-TEST-001")
                .endpointPattern("/api/v1/support/tickets")
                .operationCategory("INTERACTIVE_READ")
                .targetMedianMs(45)
                .targetP95Ms(150)
                .targetP99Ms(300)
                .maxErrorRatePercent(0.1)
                .measurementWindowMinutes(15)
                .enabled(true)
                .description("Test ticket read SLO")
                .build();

        when(sloRepository.existsBySloId("SLO-TEST-001")).thenReturn(false);
        when(sloRepository.save(any(SupportPerformanceSloEntity.class))).thenAnswer(invocation -> {
            SupportPerformanceSloEntity entity = invocation.getArgument(0);
            entity.setId(10L);
            entity.setCreatedAt(OffsetDateTime.now());
            entity.setUpdatedAt(OffsetDateTime.now());
            return entity;
        });

        PerformanceSloDto created = performanceService.createSlo(request, "admin@hyrrapp.com");

        assertNotNull(created);
        assertEquals("SLO-TEST-001", created.getSloId());
        assertEquals(45, created.getTargetMedianMs());
        assertEquals(150, created.getTargetP95Ms());
        assertEquals(300, created.getTargetP99Ms());
        assertTrue(created.getEnabled());
        verify(sloRepository, times(1)).save(any(SupportPerformanceSloEntity.class));
    }

    @Test
    @DisplayName("INV-PERF-01: SLO creation rejects duplicate SLO IDs with BadRequestException")
    void testSloLifecycle_PreventDuplicateSloId() {
        CreatePerformanceSloRequest request = CreatePerformanceSloRequest.builder()
                .sloId("SLO-DUPLICATE")
                .endpointPattern("/api/v1/support/tickets")
                .operationCategory("INTERACTIVE_READ")
                .targetMedianMs(50)
                .targetP95Ms(150)
                .targetP99Ms(300)
                .build();

        when(sloRepository.existsBySloId("SLO-DUPLICATE")).thenReturn(true);

        assertThrows(BadRequestException.class, () ->
                performanceService.createSlo(request, "admin"));
    }

    @Test
    @DisplayName("INV-PERF-08: Synthetic workload benchmark calculates statistical percentiles (median < P95 <= P99) and evaluates SLO compliance")
    void testSyntheticWorkload_CalculatesAccuratePercentiles_AndEvaluatesSlo() {
        RunBenchmarkRequest request = RunBenchmarkRequest.builder()
                .workloadProfile("LOAD")
                .targetEndpoint("/api/v1/support/tickets")
                .concurrencyLevel(15)
                .totalRequests(100)
                .build();

        when(benchmarkRepository.save(any(SupportPerformanceBenchmarkEntity.class))).thenAnswer(invocation -> {
            SupportPerformanceBenchmarkEntity bm = invocation.getArgument(0);
            bm.setId(100L);
            bm.setCreatedAt(OffsetDateTime.now());
            return bm;
        });

        BenchmarkResultDto result = performanceService.runBenchmark(request, "sre-engineer");

        assertNotNull(result);
        assertNotNull(result.getBenchmarkId());
        assertTrue(result.getBenchmarkId().startsWith("BM-"));
        assertEquals("LOAD", result.getWorkloadProfile());
        assertEquals(100, result.getTotalRequests());
        assertTrue(result.getLatencyMedianMs() > 0);
        assertTrue(result.getLatencyP95Ms() >= result.getLatencyMedianMs(), "P95 must be >= median");
        assertTrue(result.getLatencyP99Ms() >= result.getLatencyP95Ms(), "P99 must be >= P95");
        assertTrue(result.getThroughputRps() > 0);
        assertTrue(result.getCpuUtilizationPercent() > 0);
        assertNotNull(result.getSloMet());
        verify(benchmarkRepository, times(1)).save(any(SupportPerformanceBenchmarkEntity.class));
    }

    @Test
    @DisplayName("INV-PERF-03: Optimistic concurrency control throws OptimisticLockingFailureException on version mismatch")
    void testOptimisticConcurrency_VersionCollisionThrowsException() {
        SupportConcurrencyLockEntity entity = SupportConcurrencyLockEntity.builder()
                .id(1L)
                .resourceId("TICKET-LOCK-1001")
                .resourceType("SUPPORT_TICKET")
                .versionNumber(5L)
                .availableQuota(50)
                .consumedQuota(10)
                .lastLockedBy("system")
                .build();

        when(concurrencyLockRepository.findByResourceId("TICKET-LOCK-1001")).thenReturn(Optional.of(entity));

        SimulateConcurrencyRequest requestWithStaleVersion = SimulateConcurrencyRequest.builder()
                .resourceId("TICKET-LOCK-1001")
                .quotaToConsume(5)
                .expectedVersion(4L) // Stale version! (Current is 5)
                .build();

        assertThrows(OptimisticLockingFailureException.class, () ->
                performanceService.executeConcurrentQuotaConsumption(requestWithStaleVersion, "concurrent-worker-1"));

        verify(concurrencyLockRepository, never()).save(any(SupportConcurrencyLockEntity.class));
    }

    @Test
    @DisplayName("INV-PERF-04: Atomic quota consumption correctly deducts balance and records actor")
    void testAtomicQuotaConsumption_DeductsBalanceCorrectly() {
        SupportConcurrencyLockEntity entity = SupportConcurrencyLockEntity.builder()
                .id(1L)
                .resourceId("QUOTA-TEST-001")
                .resourceType("QUOTA_RESERVATION")
                .versionNumber(1L)
                .availableQuota(100)
                .consumedQuota(0)
                .lastLockedBy("system")
                .build();

        when(concurrencyLockRepository.findByResourceId("QUOTA-TEST-001")).thenReturn(Optional.of(entity));
        when(concurrencyLockRepository.save(any(SupportConcurrencyLockEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        SimulateConcurrencyRequest request = SimulateConcurrencyRequest.builder()
                .resourceId("QUOTA-TEST-001")
                .quotaToConsume(25)
                .idempotencyKey("KEY-12345")
                .expectedVersion(1L)
                .build();

        ConcurrencyExecutionResultDto result = performanceService.executeConcurrentQuotaConsumption(request, "worker-agent");

        assertNotNull(result);
        assertTrue(result.getSuccess());
        assertFalse(result.getIdempotentReplay());
        assertEquals(75, result.getAvailableQuota());
        assertEquals(25, result.getConsumedQuota());
        verify(concurrencyLockRepository, times(1)).save(entity);
    }

    @Test
    @DisplayName("INV-PERF-04: Quota consumption exceeding available quota throws BadRequestException")
    void testAtomicQuotaConsumption_InsufficientQuotaThrowsException() {
        SupportConcurrencyLockEntity entity = SupportConcurrencyLockEntity.builder()
                .id(1L)
                .resourceId("QUOTA-LOW-001")
                .resourceType("QUOTA_RESERVATION")
                .versionNumber(1L)
                .availableQuota(10)
                .consumedQuota(90)
                .lastLockedBy("system")
                .build();

        when(concurrencyLockRepository.findByResourceId("QUOTA-LOW-001")).thenReturn(Optional.of(entity));

        SimulateConcurrencyRequest excessiveRequest = SimulateConcurrencyRequest.builder()
                .resourceId("QUOTA-LOW-001")
                .quotaToConsume(15) // Exceeds available 10
                .build();

        assertThrows(BadRequestException.class, () ->
                performanceService.executeConcurrentQuotaConsumption(excessiveRequest, "worker-agent"));
    }

    @Test
    @DisplayName("INV-PERF-04: Idempotent replay with same idempotencyKey does not double deduct quota")
    void testAtomicQuotaConsumption_IdempotentReplayDoesNotDeductTwice() {
        SupportConcurrencyLockEntity entity = SupportConcurrencyLockEntity.builder()
                .id(1L)
                .resourceId("QUOTA-IDEM-001")
                .resourceType("QUOTA_RESERVATION")
                .versionNumber(2L)
                .availableQuota(80)
                .consumedQuota(20)
                .lastIdempotencyKey("IDEM-EXISTING-KEY-999")
                .lastLockedBy("first-worker")
                .build();

        when(concurrencyLockRepository.findByResourceId("QUOTA-IDEM-001")).thenReturn(Optional.of(entity));

        SimulateConcurrencyRequest duplicateRequest = SimulateConcurrencyRequest.builder()
                .resourceId("QUOTA-IDEM-001")
                .quotaToConsume(20)
                .idempotencyKey("IDEM-EXISTING-KEY-999") // Duplicate key!
                .build();

        ConcurrencyExecutionResultDto result = performanceService.executeConcurrentQuotaConsumption(duplicateRequest, "second-worker");

        assertNotNull(result);
        assertTrue(result.getSuccess());
        assertTrue(result.getIdempotentReplay());
        assertEquals(80, result.getAvailableQuota(), "Quota must not be deducted again");
        assertEquals(20, result.getConsumedQuota());
        verify(concurrencyLockRepository, never()).save(any(SupportConcurrencyLockEntity.class));
    }

    @Test
    @DisplayName("INV-PERF-07: Auditor Zero-Mutation Guard allows auditors read-only access but denies SLO mutations and benchmark testing")
    void testSecurityEvaluator_AuditorZeroMutationGuard_AndRolePermissions() {
        // Read Dashboard: Admin, Auditor, and Agent can all read
        assertTrue(securityEvaluator.canViewPerformanceDashboard(adminPrincipal), "Admin can view dashboard");
        assertTrue(securityEvaluator.canViewPerformanceDashboard(auditorPrincipal), "Auditor can view dashboard");
        assertTrue(securityEvaluator.canViewPerformanceDashboard(agentPrincipal), "Agent can view dashboard");

        // Manage SLO: Admin can manage, but Auditor and Agent are denied
        assertTrue(securityEvaluator.canManagePerformanceSlo(adminPrincipal), "Admin can manage SLO");
        assertFalse(securityEvaluator.canManagePerformanceSlo(auditorPrincipal), "Auditor Zero-Mutation Guard denies SLO management");
        assertFalse(securityEvaluator.canManagePerformanceSlo(agentPrincipal), "Agent cannot manage SLO");

        // Execute Performance Testing: Admin can execute, but Auditor and Agent are denied
        assertTrue(securityEvaluator.canExecutePerformanceTesting(adminPrincipal), "Admin can execute testing");
        assertFalse(securityEvaluator.canExecutePerformanceTesting(auditorPrincipal), "Auditor Zero-Mutation Guard denies benchmark execution");
        assertFalse(securityEvaluator.canExecutePerformanceTesting(agentPrincipal), "Agent cannot execute testing");
    }
}

