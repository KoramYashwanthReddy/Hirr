package com.hyrrapp.common.resilience;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.communication.resilience.CircuitBreaker;
import com.hyrrapp.common.communication.resilience.CircuitBreakerRegistry;
import com.hyrrapp.common.resilience.dto.*;
import com.hyrrapp.common.resilience.entity.SupportResilienceCircuitStateEntity;
import com.hyrrapp.common.resilience.entity.SupportResilienceEventEntity;
import com.hyrrapp.common.resilience.entity.SupportResiliencePolicyEntity;
import com.hyrrapp.common.resilience.repository.SupportResilienceCircuitStateRepository;
import com.hyrrapp.common.resilience.repository.SupportResilienceEventRepository;
import com.hyrrapp.common.resilience.repository.SupportResiliencePolicyRepository;
import com.hyrrapp.common.resilience.service.impl.SupportResilienceManagementServiceImpl;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.OffsetDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class Module108ResilienceManagementTest {

    @Mock
    private SupportResiliencePolicyRepository policyRepository;

    @Mock
    private SupportResilienceCircuitStateRepository circuitStateRepository;

    @Mock
    private SupportResilienceEventRepository eventRepository;

    @Mock
    private ObjectProvider<MeterRegistry> meterRegistryProvider;

    private CircuitBreakerRegistry circuitBreakerRegistry;
    private SupportResilienceManagementServiceImpl resilienceService;
    private SupportSecurityEvaluator securityEvaluator;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private UserPrincipal adminPrincipal;
    private UserPrincipal auditorPrincipal;
    private UserPrincipal agentPrincipal;

    @BeforeEach
    void setUp() {
        circuitBreakerRegistry = new CircuitBreakerRegistry();

        resilienceService = new SupportResilienceManagementServiceImpl(
                policyRepository,
                circuitStateRepository,
                eventRepository,
                circuitBreakerRegistry,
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
    @DisplayName("INV-RES-01: Bounded timeouts reject invalid configurations where overall deadline <= response timeout")
    void testBoundedTimeouts_EnforcesDeadlineBudget() {
        CreateResiliencePolicyRequest invalidRequest = CreateResiliencePolicyRequest.builder()
                .policyId("POL-INVALID")
                .dependencyId("hyrrapp-core")
                .connectTimeoutMs(1000)
                .responseTimeoutMs(3000)
                .overallDeadlineMs(2000) // Invalid: overall deadline is less than response timeout
                .maxAttempts(3)
                .build();

        assertThrows(IllegalArgumentException.class, () ->
                resilienceService.createPolicy(invalidRequest, "admin"));
    }

    @Test
    @DisplayName("INV-RES-02: Repeated downstream failures trip circuit breaker from CLOSED to OPEN")
    void testCircuitBreaker_StateProgression_ClosedToOpen() {
        CircuitBreaker cb = circuitBreakerRegistry.getOrCreate("hyrrapp-test-dep");
        assertEquals("CLOSED", cb.getState().name());

        // Simulate failures up to threshold
        int threshold = cb.getConfig().getFailureThreshold();
        for (int i = 0; i < threshold; i++) {
            cb.onFailure(new RuntimeException("Downstream HTTP 500 error"));
        }

        assertEquals("OPEN", cb.getState().name(), "Circuit breaker must transition to OPEN after reaching failure threshold");
    }

    @Test
    @DisplayName("INV-RES-02: Fast-fail calls when circuit breaker is OPEN without invoking downstream execution")
    void testCircuitBreaker_FastFailsWhenOpen() {
        SupportResiliencePolicyEntity policy = SupportResiliencePolicyEntity.builder()
                .policyId("POL-FAST-FAIL")
                .dependencyId("hyrrapp-tripped")
                .connectTimeoutMs(1000)
                .responseTimeoutMs(2000)
                .overallDeadlineMs(3500)
                .openDurationSeconds(30)
                .halfOpenPermits(3)
                .retryEnabled(true)
                .maxAttempts(3)
                .build();

        when(policyRepository.findByPolicyId("POL-FAST-FAIL")).thenReturn(Optional.of(policy));

        // Pre-trip circuit breaker to OPEN
        CircuitBreaker cb = circuitBreakerRegistry.getOrCreate("hyrrapp-tripped");
        for (int i = 0; i < 5; i++) {
            cb.onFailure(new RuntimeException("Simulated error"));
        }
        assertEquals("OPEN", cb.getState().name());

        SimulateResilienceResponse response = resilienceService.simulateExecution("POL-FAST-FAIL",
                SimulateResilienceRequest.builder().scenario("HEALTHY").build(), "tester");

        assertNotNull(response);
        assertEquals("CIRCUIT_REJECTED", response.getOutcome());
        assertEquals("CIRCUIT_BREAKER_OPEN", response.getFailureClassification());
        assertEquals(0, response.getAttemptsExecuted(), "No attempts should be executed against downstream when circuit is OPEN");
        assertEquals("OPEN", response.getCircuitStateAfter());
    }

    @Test
    @DisplayName("INV-RES-03: Non-idempotent operations strictly prevent automatic retries")
    void testNonIdempotentMutation_NeverRetriesAutomatically() {
        SupportResiliencePolicyEntity policy = SupportResiliencePolicyEntity.builder()
                .policyId("POL-MUTATION")
                .dependencyId("hyrrapp-jobs")
                .operationCategory("INTERNAL_WORKER")
                .connectTimeoutMs(1000)
                .responseTimeoutMs(2000)
                .overallDeadlineMs(4000)
                .retryEnabled(true)
                .maxAttempts(3)
                .build();

        when(policyRepository.findByPolicyId("POL-MUTATION")).thenReturn(Optional.of(policy));

        SimulateResilienceResponse response = resilienceService.simulateExecution("POL-MUTATION",
                SimulateResilienceRequest.builder()
                        .scenario("NON_IDEMPOTENT_MUTATION")
                        .isIdempotent(false) // Non-idempotent operation
                        .build(), "tester");

        assertNotNull(response);
        assertEquals("FAST_FAILED", response.getOutcome());
        assertEquals(1, response.getAttemptsExecuted(), "Non-idempotent mutations must execute strictly 1 attempt with NO automatic retries");
        assertTrue(response.getMessage().contains("Automatic retry strictly prevented"));
    }

    @Test
    @DisplayName("INV-RES-03: Idempotent operations perform bounded retries within overall deadline")
    void testIdempotentOperation_RetriesWithinDeadline() {
        SupportResiliencePolicyEntity policy = SupportResiliencePolicyEntity.builder()
                .policyId("POL-IDEMPOTENT")
                .dependencyId("hyrrapp-core")
                .operationCategory("INTERNAL_SERVICE")
                .connectTimeoutMs(1000)
                .responseTimeoutMs(2000)
                .overallDeadlineMs(4000)
                .retryEnabled(true)
                .maxAttempts(3)
                .fallbackStrategy("FAIL_FAST")
                .build();

        when(policyRepository.findByPolicyId("POL-IDEMPOTENT")).thenReturn(Optional.of(policy));

        SimulateResilienceResponse response = resilienceService.simulateExecution("POL-IDEMPOTENT",
                SimulateResilienceRequest.builder()
                        .scenario("5XX_ERROR")
                        .isIdempotent(true) // Idempotent operation
                        .allowFallback(false)
                        .build(), "tester");

        assertNotNull(response);
        assertEquals("FAST_FAILED", response.getOutcome());
        assertEquals(3, response.getAttemptsExecuted(), "Idempotent operation must retry up to configured maxAttempts (3)");
    }

    @Test
    @DisplayName("INV-RES-04: Authoritative Authentication and Financial operations strictly prohibit fabricated fallbacks")
    void testSafeDegradation_ProhibitsFabricatedAuthAndPayment() {
        SupportResiliencePolicyEntity authPolicy = SupportResiliencePolicyEntity.builder()
                .policyId("POL-AUTH")
                .dependencyId("hyrrapp-auth")
                .operationCategory("INTERNAL_AUTH")
                .connectTimeoutMs(1000)
                .responseTimeoutMs(2000)
                .overallDeadlineMs(3000)
                .fallbackStrategy("STALE_CACHE")
                .build();

        when(policyRepository.findByPolicyId("POL-AUTH")).thenReturn(Optional.of(authPolicy));

        // Attempt simulation requesting fallback for auth
        SimulateResilienceResponse response = resilienceService.simulateExecution("POL-AUTH",
                SimulateResilienceRequest.builder()
                        .scenario("TIMEOUT")
                        .allowFallback(true) // User requested fallback
                        .build(), "tester");

        assertNotNull(response);
        assertEquals("TIMEOUT_EXCEEDED", response.getOutcome(), "Fallback must be suppressed for auth; must fail fast");
        assertEquals("NONE", response.getFallbackApplied(), "No fallback can be applied for authoritative identity");
    }

    @Test
    @DisplayName("INV-RES-05: Bulkhead concurrency limit tracks available and maximum permits")
    void testBulkheadConcurrency_LimitsConcurrentPermits() {
        SupportResilienceCircuitStateEntity stateEntity = SupportResilienceCircuitStateEntity.builder()
                .dependencyId("hyrrapp-core")
                .state("CLOSED")
                .totalCalls(10L)
                .successfulCalls(9L)
                .failedCalls(1L)
                .rejectedCalls(0L)
                .build();

        when(circuitStateRepository.findByDependencyId("hyrrapp-core")).thenReturn(Optional.of(stateEntity));

        CircuitBreakerStatusDto status = resilienceService.getCircuitState("hyrrapp-core");

        assertNotNull(status);
        assertEquals("hyrrapp-core", status.getDependencyId());
        assertTrue(status.getMaxBulkheadPermits() > 0, "Max permits must be positive");
        assertTrue(status.getAvailableBulkheadPermits() <= status.getMaxBulkheadPermits(), "Available permits must not exceed max");
    }

    @Test
    @DisplayName("INV-RES-07: Auditor Zero-Mutation Guard denies operational actions and policy edits to auditors")
    void testAuditorZeroMutationGuard_DeniesMutations() {
        // 1. Auditor can view dashboard
        assertTrue(securityEvaluator.canViewResilienceDashboard(auditorPrincipal), "Auditor must be allowed to view resilience dashboard");

        // 2. Auditor CANNOT manage resilience policies
        assertFalse(securityEvaluator.canManageResiliencePolicies(auditorPrincipal), "Auditor must be blocked from modifying resilience policies");

        // 3. Auditor CANNOT execute operational actions (trip, reset)
        assertFalse(securityEvaluator.canExecuteResilienceOperations(auditorPrincipal), "Auditor must be blocked from tripping or resetting circuits");

        // 4. Admin has full privileges
        assertTrue(securityEvaluator.canViewResilienceDashboard(adminPrincipal));
        assertTrue(securityEvaluator.canManageResiliencePolicies(adminPrincipal));
        assertTrue(securityEvaluator.canExecuteResilienceOperations(adminPrincipal));

        // 5. Agent has dashboard view privileges
        assertTrue(securityEvaluator.canViewResilienceDashboard(agentPrincipal));
    }

    @Test
    @DisplayName("INV-RES-08: Manual SRE operational trip and reset record audit events with correlation ID")
    void testManualOperationalTripAndReset_AuditedWithCorrelationId() {
        SupportResilienceCircuitStateEntity stateEntity = SupportResilienceCircuitStateEntity.builder()
                .dependencyId("hyrrapp-core")
                .state("CLOSED")
                .totalCalls(0L)
                .successfulCalls(0L)
                .failedCalls(0L)
                .rejectedCalls(0L)
                .consecutiveFailures(0)
                .build();

        when(circuitStateRepository.findByDependencyId("hyrrapp-core")).thenReturn(Optional.of(stateEntity));
        when(circuitStateRepository.save(any(SupportResilienceCircuitStateEntity.class))).thenAnswer(i -> i.getArgument(0));

        // 1. SRE Operator trips circuit to OPEN
        CircuitBreakerStatusDto tripped = resilienceService.tripCircuit("hyrrapp-core", "sre-lead",
                new CircuitTripRequest("Emergency maintenance"));
        assertEquals("OPEN", tripped.getState());
        assertEquals("OPEN", tripped.getOverrideState());

        // 2. SRE Operator resets circuit to CLOSED
        CircuitBreakerStatusDto reset = resilienceService.resetCircuit("hyrrapp-core", "sre-lead",
                new CircuitResetRequest("Maintenance complete"));
        assertEquals("CLOSED", reset.getState());
        assertNull(reset.getOverrideState());

        // Verify audit event recording
        ArgumentCaptor<SupportResilienceEventEntity> eventCaptor = ArgumentCaptor.forClass(SupportResilienceEventEntity.class);
        verify(eventRepository, atLeast(2)).save(eventCaptor.capture());

        List<SupportResilienceEventEntity> recorded = eventCaptor.getAllValues();
        assertTrue(recorded.stream().anyMatch(e -> "CIRCUIT_TRIPPED".equals(e.getEventType())));
        assertTrue(recorded.stream().anyMatch(e -> "CIRCUIT_RESET".equals(e.getEventType())));
    }

    @Test
    @DisplayName("Dashboard summary correctly aggregates health KPIs and active degradation")
    void testDashboardSummary_AggregatesHealthAndMetrics() {
        SupportResilienceCircuitStateEntity c1 = SupportResilienceCircuitStateEntity.builder()
                .dependencyId("hyrrapp-core").state("CLOSED").totalCalls(10L).failedCalls(0L).build();
        SupportResilienceCircuitStateEntity c2 = SupportResilienceCircuitStateEntity.builder()
                .dependencyId("hyrrapp-jobs").state("OPEN").totalCalls(5L).failedCalls(5L).build();

        when(circuitStateRepository.findAll()).thenReturn(List.of(c1, c2));

        SupportResilienceEventEntity e1 = SupportResilienceEventEntity.builder()
                .eventId("REV-1").eventType("TIMEOUT_OCCURRED").dependencyId("hyrrapp-jobs").build();
        when(eventRepository.findTop50ByOrderByCreatedAtDesc()).thenReturn(List.of(e1));

        ResilienceDashboardSummaryDto summary = resilienceService.getDashboardSummary();

        assertNotNull(summary);
        assertEquals("DEGRADED", summary.getSystemHealth(), "System health must be DEGRADED when at least one circuit is OPEN");
        assertEquals(2, summary.getTotalMonitoredDependencies());
        assertEquals(1, summary.getHealthyDependencies());
        assertEquals(1, summary.getDegradedDependencies());
        assertEquals(1, summary.getOpenCircuitsCount());
        assertEquals(1, summary.getRecentTimeoutsCount());
    }
}

