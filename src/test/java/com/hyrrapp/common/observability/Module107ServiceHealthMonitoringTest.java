package com.hyrrapp.common.observability;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.observability.dto.*;
import com.hyrrapp.common.observability.entity.SupportAlertLifecycleEventEntity;
import com.hyrrapp.common.observability.entity.SupportAlertOccurrenceEntity;
import com.hyrrapp.common.observability.entity.SupportAlertRuleEntity;
import com.hyrrapp.common.observability.entity.SupportMonitoredServiceEntity;
import com.hyrrapp.common.observability.health.HyrrAppLivenessProbeIndicator;
import com.hyrrapp.common.observability.repository.SupportAlertLifecycleEventRepository;
import com.hyrrapp.common.observability.repository.SupportAlertOccurrenceRepository;
import com.hyrrapp.common.observability.repository.SupportAlertRuleRepository;
import com.hyrrapp.common.observability.repository.SupportMonitoredServiceRepository;
import com.hyrrapp.common.observability.service.impl.SupportAlertManagementServiceImpl;
import com.hyrrapp.common.observability.service.impl.SupportServiceHealthMonitoringServiceImpl;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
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
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import javax.sql.DataSource;
import java.sql.Connection;
import java.time.OffsetDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class Module107ServiceHealthMonitoringTest {

    @Mock
    private SupportMonitoredServiceRepository serviceRepository;

    @Mock
    private SupportAlertOccurrenceRepository occurrenceRepository;

    @Mock
    private SupportAlertRuleRepository ruleRepository;

    @Mock
    private SupportAlertLifecycleEventRepository lifecycleEventRepository;

    @Mock
    private ObjectProvider<DataSource> dataSourceProvider;

    @Mock
    private DataSource dataSource;

    @Mock
    private Connection connection;

    @Mock
    private ObjectProvider<NotificationService> notificationServiceProvider;

    @Mock
    private NotificationService notificationService;

    private SupportServiceHealthMonitoringServiceImpl healthMonitoringService;
    private SupportAlertManagementServiceImpl alertManagementService;
    private SupportSecurityEvaluator securityEvaluator;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private UserPrincipal adminPrincipal;
    private UserPrincipal auditorPrincipal;
    private UserPrincipal agentPrincipal;

    @BeforeEach
    void setUp() throws Exception {
        when(dataSourceProvider.getIfAvailable()).thenReturn(dataSource);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.isValid(anyInt())).thenReturn(true);

        when(notificationServiceProvider.getIfAvailable()).thenReturn(notificationService);

        healthMonitoringService = new SupportServiceHealthMonitoringServiceImpl(
                serviceRepository,
                occurrenceRepository,
                dataSourceProvider,
                objectMapper
        );

        alertManagementService = new SupportAlertManagementServiceImpl(
                ruleRepository,
                occurrenceRepository,
                lifecycleEventRepository,
                notificationServiceProvider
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
    @DisplayName("INV-MON-01: Liveness probe is decoupled from external database/cache dependencies")
    void testLivenessProbe_DecoupledFromExternalDependencies() {
        HyrrAppLivenessProbeIndicator livenessIndicator = new HyrrAppLivenessProbeIndicator();
        Health liveness = livenessIndicator.health();

        assertEquals(Status.UP, liveness.getStatus(), "Liveness probe must be UP regardless of external dependency status");
        assertEquals("KUBERNETES_LIVENESS", liveness.getDetails().get("probe"));
        assertEquals(true, liveness.getDetails().get("dependencyDecoupled"));
    }

    @Test
    @DisplayName("INV-MON-02: Health check probe completes within bounded timeout <= 2000ms")
    void testHealthProbe_EnforcesBoundedTimeout() {
        SupportMonitoredServiceEntity entity = SupportMonitoredServiceEntity.builder()
                .serviceId("hyrrapp-core")
                .serviceName("HyrrApp Core Service")
                .environment("production")
                .healthStatus("HEALTHY")
                .readinessStatus("READY")
                .livenessStatus("ALIVE")
                .consecutiveFailures(0)
                .build();

        when(serviceRepository.findByServiceId("hyrrapp-core")).thenReturn(Optional.of(entity));
        when(serviceRepository.save(any(SupportMonitoredServiceEntity.class))).thenAnswer(i -> i.getArgument(0));

        long start = System.currentTimeMillis();
        ServiceHealthProbeResultDto result = healthMonitoringService.probeService("hyrrapp-core");
        long elapsed = System.currentTimeMillis() - start;

        assertNotNull(result);
        assertEquals("hyrrapp-core", result.getServiceId());
        assertEquals("HEALTHY", result.getOverallStatus());
        assertEquals("READY", result.getReadinessStatus());
        assertEquals("ALIVE", result.getLivenessStatus());
        assertTrue(elapsed < 2000, "Health probe execution must be bounded under 2000ms, elapsed was: " + elapsed + "ms");
    }

    @Test
    @DisplayName("INV-MON-03: Deterministic alert fingerprinting produces identical SHA-256 digest")
    void testDeterministicFingerprinting_ProducesIdenticalHash() {
        String fp1 = SupportAlertManagementServiceImpl.computeFingerprint("RULE-SLO-FAST-BURN", "hyrrapp-core", "http.server.requests.errors", "production");
        String fp2 = SupportAlertManagementServiceImpl.computeFingerprint("RULE-SLO-FAST-BURN", "hyrrapp-core", "http.server.requests.errors", "production");
        String fpDiff = SupportAlertManagementServiceImpl.computeFingerprint("RULE-SLO-FAST-BURN", "hyrrapp-auth", "http.server.requests.errors", "production");

        assertNotNull(fp1);
        assertEquals(64, fp1.length(), "SHA-256 hex string must be exactly 64 characters");
        assertEquals(fp1, fp2, "Fingerprint must be deterministic for identical inputs");
        assertNotEquals(fp1, fpDiff, "Fingerprint must differ when serviceId changes");
    }

    @Test
    @DisplayName("INV-MON-03 & INV-MON-04: Alert deduplication increments occurrence count on repeated breaches without duplicates")
    void testAlertDeduplication_RepeatedBreachIncrementsOccurrenceCount() {
        SupportAlertRuleEntity rule = SupportAlertRuleEntity.builder()
                .ruleId("RULE-P95-LATENCY")
                .ruleName("P95 Latency High")
                .serviceId("hyrrapp-core")
                .metricName("http.server.requests.p95")
                .operator(">")
                .threshold(200.0)
                .severity("SEV_2_MAJOR")
                .enabled(true)
                .build();

        when(ruleRepository.findByRuleId("RULE-P95-LATENCY")).thenReturn(Optional.of(rule));

        String fingerprint = SupportAlertManagementServiceImpl.computeFingerprint("RULE-P95-LATENCY", "hyrrapp-core", "http.server.requests.p95", "production");

        SupportAlertOccurrenceEntity existingOccurrence = SupportAlertOccurrenceEntity.builder()
                .alertId("ALT-TEST0001")
                .ruleId("RULE-P95-LATENCY")
                .fingerprint(fingerprint)
                .serviceId("hyrrapp-core")
                .metricName("http.server.requests.p95")
                .severity("SEV_2_MAJOR")
                .status("FIRING")
                .currentValue(250.0)
                .thresholdValue(200.0)
                .summary("Breached latency")
                .occurrenceCount(1)
                .firstTriggeredAt(OffsetDateTime.now().minusMinutes(5))
                .lastTriggeredAt(OffsetDateTime.now().minusMinutes(5))
                .build();

        when(occurrenceRepository.findByFingerprint(fingerprint)).thenReturn(Optional.of(existingOccurrence));
        when(occurrenceRepository.save(any(SupportAlertOccurrenceEntity.class))).thenAnswer(i -> i.getArgument(0));

        // Evaluate second breach with 310.0 ms
        AlertOccurrenceDto result = alertManagementService.evaluateRule("RULE-P95-LATENCY", 310.0);

        assertNotNull(result);
        assertEquals("ALT-TEST0001", result.getAlertId());
        assertEquals("FIRING", result.getStatus());
        assertEquals(2, result.getOccurrenceCount(), "Occurrence count must increment to 2 on repeated breach");
        assertEquals(310.0, result.getCurrentValue(), "Current value must be updated to newest reading");

        verify(occurrenceRepository, times(1)).save(existingOccurrence);
        verify(lifecycleEventRepository, times(1)).save(any(SupportAlertLifecycleEventEntity.class));
    }

    @Test
    @DisplayName("INV-MON-04: Strict alert lifecycle progression and terminal state constraints")
    void testAlertLifecycle_StrictStateTransitions() {
        SupportAlertOccurrenceEntity occurrence = SupportAlertOccurrenceEntity.builder()
                .alertId("ALT-LIFE001")
                .ruleId("RULE-DB-POOL")
                .fingerprint("fp-life-001")
                .serviceId("hyrrapp-core")
                .metricName("hikaricp.connections.active")
                .severity("SEV_1_CRITICAL")
                .status("FIRING")
                .currentValue(19.0)
                .thresholdValue(18.0)
                .occurrenceCount(1)
                .firstTriggeredAt(OffsetDateTime.now())
                .lastTriggeredAt(OffsetDateTime.now())
                .build();

        when(occurrenceRepository.findByAlertId("ALT-LIFE001")).thenReturn(Optional.of(occurrence));
        when(occurrenceRepository.save(any(SupportAlertOccurrenceEntity.class))).thenAnswer(i -> i.getArgument(0));

        // 1. Transition: FIRING -> ACKNOWLEDGED
        AlertOccurrenceDto acked = alertManagementService.acknowledgeAlert("ALT-LIFE001", "sre-lead", new AcknowledgeAlertRequest("Investigating"));
        assertEquals("ACKNOWLEDGED", acked.getStatus());
        assertEquals("sre-lead", acked.getAcknowledgedBy());

        // 2. Transition: ACKNOWLEDGED -> RESOLVED
        AlertOccurrenceDto resolved = alertManagementService.resolveAlert("ALT-LIFE001", "sre-lead", new ResolveAlertRequest("Pool cleared"));
        assertEquals("RESOLVED", resolved.getStatus());
        assertEquals("sre-lead", resolved.getResolvedBy());

        // 3. Invalid Transition: Acknowledge an already resolved alert must throw IllegalStateException
        assertThrows(IllegalStateException.class, () ->
                alertManagementService.acknowledgeAlert("ALT-LIFE001", "sre-lead", new AcknowledgeAlertRequest("Re-ack")));
    }

    @Test
    @DisplayName("INV-MON-05: Automated recovery synchronizes alert to RESOLVED on metric normalization")
    void testAutomatedRecovery_SynchronizesToResolved() {
        SupportAlertRuleEntity rule = SupportAlertRuleEntity.builder()
                .ruleId("RULE-OUTBOX-LAG")
                .serviceId("hyrrapp-core")
                .metricName("outbox.pending.messages")
                .operator(">")
                .threshold(100.0)
                .severity("SEV_2_MAJOR")
                .enabled(true)
                .build();

        when(ruleRepository.findByRuleId("RULE-OUTBOX-LAG")).thenReturn(Optional.of(rule));

        String fingerprint = SupportAlertManagementServiceImpl.computeFingerprint("RULE-OUTBOX-LAG", "hyrrapp-core", "outbox.pending.messages", "production");

        SupportAlertOccurrenceEntity activeOccurrence = SupportAlertOccurrenceEntity.builder()
                .alertId("ALT-OUTBOX-99")
                .ruleId("RULE-OUTBOX-LAG")
                .fingerprint(fingerprint)
                .serviceId("hyrrapp-core")
                .metricName("outbox.pending.messages")
                .severity("SEV_2_MAJOR")
                .status("FIRING")
                .currentValue(150.0)
                .thresholdValue(100.0)
                .occurrenceCount(3)
                .firstTriggeredAt(OffsetDateTime.now().minusMinutes(10))
                .lastTriggeredAt(OffsetDateTime.now().minusMinutes(2))
                .build();

        when(occurrenceRepository.findByFingerprint(fingerprint)).thenReturn(Optional.of(activeOccurrence));
        when(occurrenceRepository.save(any(SupportAlertOccurrenceEntity.class))).thenAnswer(i -> i.getArgument(0));

        // Evaluate with normal metric (15 messages <= 100 threshold)
        AlertOccurrenceDto recovered = alertManagementService.evaluateRule("RULE-OUTBOX-LAG", 15.0);

        assertNotNull(recovered, "Automated recovery must return updated alert");
        assertEquals("RESOLVED", recovered.getStatus());
        assertEquals("SYSTEM_AUTO_RECOVERY", recovered.getResolvedBy());
        assertTrue(recovered.getResolutionReason().contains("Metric normalized"));

        verify(occurrenceRepository).save(activeOccurrence);
        verify(lifecycleEventRepository).save(any(SupportAlertLifecycleEventEntity.class));
    }

    @Test
    @DisplayName("INV-MON-08: Idempotent notification dispatch contains deterministic idempotency key")
    void testNotificationDispatch_UsesStableIdempotencyKey() {
        SupportAlertRuleEntity rule = SupportAlertRuleEntity.builder()
                .ruleId("RULE-CRITICAL-SEV1")
                .serviceId("hyrrapp-core")
                .metricName("system.errors")
                .operator(">")
                .threshold(0.0)
                .severity("SEV_1_CRITICAL")
                .enabled(true)
                .build();

        when(ruleRepository.findByRuleId("RULE-CRITICAL-SEV1")).thenReturn(Optional.of(rule));
        when(occurrenceRepository.findByFingerprint(anyString())).thenReturn(Optional.empty());
        when(occurrenceRepository.save(any(SupportAlertOccurrenceEntity.class))).thenAnswer(i -> i.getArgument(0));

        alertManagementService.evaluateRule("RULE-CRITICAL-SEV1", 5.0);

        ArgumentCaptor<CreateNotificationCommand> cmdCaptor = ArgumentCaptor.forClass(CreateNotificationCommand.class);
        verify(notificationService).createNotification(cmdCaptor.capture());

        CreateNotificationCommand dispatched = cmdCaptor.getValue();
        assertNotNull(dispatched);
        assertNotNull(dispatched.getIdempotencyKey());
        assertTrue(dispatched.getIdempotencyKey().startsWith("ALERT:"));
        assertTrue(dispatched.getIdempotencyKey().contains("FIRING:1"));
    }

    @Test
    @DisplayName("INV-MON-07: Auditor Zero-Mutation Guard denies alert state changes and rule edits to auditors")
    void testAuditorZeroMutationGuard_DeniesMutations() {
        // 1. Auditor can view dashboard
        assertTrue(securityEvaluator.canViewHealthDashboard(auditorPrincipal), "Auditor must be allowed to view health dashboard");

        // 2. Auditor CANNOT manage alerts (acknowledge, resolve, suppress)
        assertFalse(securityEvaluator.canManageAlerts(auditorPrincipal), "Auditor must be blocked from acknowledging or resolving alerts");

        // 3. Auditor CANNOT manage alert rules
        assertFalse(securityEvaluator.canManageAlertRules(auditorPrincipal), "Auditor must be blocked from managing alert rules");

        // 4. Auditor CANNOT manage monitoring config / probes
        assertFalse(securityEvaluator.canManageMonitoringConfig(auditorPrincipal), "Auditor must be blocked from managing monitoring config");

        // 5. Admin has full management privileges
        assertTrue(securityEvaluator.canViewHealthDashboard(adminPrincipal));
        assertTrue(securityEvaluator.canManageAlerts(adminPrincipal));
        assertTrue(securityEvaluator.canManageAlertRules(adminPrincipal));
        assertTrue(securityEvaluator.canManageMonitoringConfig(adminPrincipal));

        // 6. Support agent can view dashboard and acknowledge alerts
        assertTrue(securityEvaluator.canViewHealthDashboard(agentPrincipal));
        assertTrue(securityEvaluator.canManageAlerts(agentPrincipal));
    }

    @Test
    @DisplayName("Dashboard summary correctly aggregates health KPIs and active incidents")
    void testDashboardSummary_AggregatesCountsAndSystemStatus() {
        SupportMonitoredServiceEntity s1 = SupportMonitoredServiceEntity.builder()
                .serviceId("srv-1").healthStatus("HEALTHY").build();
        SupportMonitoredServiceEntity s2 = SupportMonitoredServiceEntity.builder()
                .serviceId("srv-2").healthStatus("DEGRADED").build();

        when(serviceRepository.findAll()).thenReturn(List.of(s1, s2));

        SupportAlertOccurrenceEntity a1 = SupportAlertOccurrenceEntity.builder()
                .alertId("ALT-1").status("FIRING").severity("SEV_2_MAJOR")
                .currentValue(10.0).thresholdValue(5.0).occurrenceCount(1).build();

        when(occurrenceRepository.findByStatusIn(anyList())).thenReturn(List.of(a1));

        OperationalDashboardSummaryDto summary = healthMonitoringService.getDashboardSummary();

        assertNotNull(summary);
        assertEquals("DEGRADED", summary.getSystemStatus(), "System status should be DEGRADED when at least one service is degraded");
        assertEquals(2, summary.getTotalServices());
        assertEquals(1, summary.getHealthyServices());
        assertEquals(1, summary.getDegradedServices());
        assertEquals(0, summary.getUnhealthyServices());
        assertEquals(1, summary.getActiveAlertsCount());
        assertEquals(1, summary.getMajorAlertsCount());
        assertEquals(0, summary.getCriticalAlertsCount());
        assertNotNull(summary.getSystemMetrics());
    }

    @Test
    @DisplayName("Alert Rule CRUD enforces uniqueness and updates mutable configuration")
    void testRuleCRUD_ValidatesAndPersistsRules() {
        CreateAlertRuleRequest createReq = CreateAlertRuleRequest.builder()
                .ruleId("RULE-NEW")
                .ruleName("New SLA Rule")
                .serviceId("hyrrapp-core")
                .metricName("response.time")
                .operator(">")
                .threshold(500.0)
                .severity("SEV_2_MAJOR")
                .enabled(true)
                .build();

        when(ruleRepository.findByRuleId("RULE-NEW")).thenReturn(Optional.empty());
        when(ruleRepository.save(any(SupportAlertRuleEntity.class))).thenAnswer(i -> i.getArgument(0));

        AlertRuleDto created = alertManagementService.createRule(createReq, "admin");
        assertNotNull(created);
        assertEquals("RULE-NEW", created.getRuleId());
        assertEquals(500.0, created.getThreshold());

        // Test duplicate rule ID rejection
        when(ruleRepository.findByRuleId("RULE-NEW")).thenReturn(Optional.of(SupportAlertRuleEntity.builder().ruleId("RULE-NEW").build()));
        assertThrows(IllegalArgumentException.class, () -> alertManagementService.createRule(createReq, "admin"));
    }
}
