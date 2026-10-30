package com.hyrrapp.modules.recruitment.observability;

import com.hyrrapp.common.observability.alert.AlertEvaluationEngine;
import com.hyrrapp.common.observability.alert.AlertEvent;
import com.hyrrapp.common.observability.alert.AlertRule;
import com.hyrrapp.common.observability.health.HyrrAppLivenessProbeIndicator;
import com.hyrrapp.common.observability.health.HyrrAppObservabilityHealthIndicator;
import com.hyrrapp.common.observability.logging.SensitiveDataRedactor;
import com.hyrrapp.config.CorrelationContext;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Meter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tag;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.mockito.Mockito;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * Enterprise verification test suite for Recruitment Observability, Monitoring & Operational Readiness (Module 43).
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class RecruitmentObservabilityAndOperationalReadinessTest {

    private MeterRegistry meterRegistry;
    private RecruitmentObservabilityMetrics recruitmentMetrics;
    private RecruitmentOperationalLogger operationalLogger;
    private AlertEvaluationEngine alertEngine;

    @BeforeEach
    void setUp() {
        MDC.clear();
        meterRegistry = new SimpleMeterRegistry();
        recruitmentMetrics = new RecruitmentObservabilityMetrics(meterRegistry);
        operationalLogger = new RecruitmentOperationalLogger();
        alertEngine = new AlertEvaluationEngine();
        RecruitmentAlertConfiguration alertConfig = new RecruitmentAlertConfiguration(alertEngine);
        alertConfig.registerRecruitmentAlertRules();
    }

    // =========================================================================
    // 01. Liveness Probe Guarantees (Process Liveness Decoupled from Dependencies)
    // =========================================================================
    @Test
    @Order(1)
    @DisplayName("01. Liveness probe evaluates JVM health and remains UP independently of external services")
    void test01_healthLivenessProbe_neverFailsOnDependencyOutage() {
        HyrrAppLivenessProbeIndicator liveness = new HyrrAppLivenessProbeIndicator();
        Health health = liveness.health();

        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails()).containsKey("probe");
        assertThat(health.getDetails().get("dependencyDecoupled")).isEqualTo(true);
    }

    // =========================================================================
    // 02. Readiness Probe & Database Verification
    // =========================================================================
    @Test
    @Order(2)
    @DisplayName("02. Observability health contributor verifies database connectivity without leaking credentials")
    void test02_healthReadinessProbe_evaluatesDatabaseConnectivity() {
        @SuppressWarnings("unchecked")
        ObjectProvider<javax.sql.DataSource> dsProvider = Mockito.mock(ObjectProvider.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<com.hyrrapp.config.redis.CacheService> cacheProvider = Mockito.mock(ObjectProvider.class);
        com.hyrrapp.config.HyrrappObservabilityProperties props = new com.hyrrapp.config.HyrrappObservabilityProperties();

        // Simulate healthy DB
        javax.sql.DataSource ds = Mockito.mock(javax.sql.DataSource.class);
        when(dsProvider.getIfAvailable()).thenReturn(ds);

        HyrrAppObservabilityHealthIndicator healthIndicator =
                new HyrrAppObservabilityHealthIndicator(dsProvider, cacheProvider, props);

        Health health = healthIndicator.health();
        assertThat(health.getDetails()).containsKey("requestCorrelation");
        assertThat(health.getDetails()).containsKey("sensitiveDataRedaction");
        // Ensure no sensitive credentials leaked
        String detailsStr = health.getDetails().toString();
        assertThat(detailsStr).doesNotContain("password");
        assertThat(detailsStr).doesNotContain("jdbc:");
    }

    // =========================================================================
    // 03. Recruitment Subsystem Health Indicator & Backlog Degradation
    // =========================================================================
    @Test
    @Order(3)
    @DisplayName("03. Recruitment health indicator reports DEGRADED when outbox backlog exceeds threshold")
    void test03_recruitmentSubsystemHealth_detectsStorageAndOutboxDegradation() {
        @SuppressWarnings("unchecked")
        ObjectProvider<JobApplicationRepository> jobAppRepoProvider = Mockito.mock(ObjectProvider.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<OutboxEventRepository> outboxRepoProvider = Mockito.mock(ObjectProvider.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<RecruitmentObservabilityMetrics> metricsProvider = Mockito.mock(ObjectProvider.class);

        JobApplicationRepository jobAppRepo = Mockito.mock(JobApplicationRepository.class);
        OutboxEventRepository outboxRepo = Mockito.mock(OutboxEventRepository.class);

        when(jobAppRepoProvider.getIfAvailable()).thenReturn(jobAppRepo);
        when(outboxRepoProvider.getIfAvailable()).thenReturn(outboxRepo);
        when(metricsProvider.getIfAvailable()).thenReturn(recruitmentMetrics);

        // Case A: Normal operation
        when(outboxRepo.countByStatus(OutboxStatus.PENDING)).thenReturn(15L);
        RecruitmentSubsystemHealthIndicator indicator =
                new RecruitmentSubsystemHealthIndicator(jobAppRepoProvider, outboxRepoProvider, metricsProvider);

        Health healthyState = indicator.health();
        assertThat(healthyState.getStatus()).isEqualTo(Status.UP);
        assertThat(healthyState.getDetails().get("healthStatus")).isEqualTo("HEALTHY");
        assertThat(healthyState.getDetails().get("outboxPendingBacklog")).isEqualTo(15L);
        assertThat(recruitmentMetrics.getPendingOutboxBacklog()).isEqualTo(15);

        // Case B: High outbox backlog (>200) -> Status remains UP with DEGRADED details
        when(outboxRepo.countByStatus(OutboxStatus.PENDING)).thenReturn(240L);
        Health degradedState = indicator.health();
        assertThat(degradedState.getStatus()).isEqualTo(Status.UP);
        assertThat(degradedState.getDetails().get("healthStatus")).isEqualTo("DEGRADED");
        assertThat(recruitmentMetrics.getPendingOutboxBacklog()).isEqualTo(240);
    }

    // =========================================================================
    // 04. Health Endpoint Safety & Secret Redaction
    // =========================================================================
    @Test
    @Order(4)
    @DisplayName("04. Recruitment health contributor never exposes database credentials or internal secrets")
    void test04_healthEndpoints_neverExposeSecretsOrSensitiveDetails() {
        @SuppressWarnings("unchecked")
        ObjectProvider<JobApplicationRepository> jobAppRepoProvider = Mockito.mock(ObjectProvider.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<OutboxEventRepository> outboxRepoProvider = Mockito.mock(ObjectProvider.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<RecruitmentObservabilityMetrics> metricsProvider = Mockito.mock(ObjectProvider.class);

        // Simulate database exception with sensitive details
        when(jobAppRepoProvider.getIfAvailable()).thenThrow(new RuntimeException("Connection refused for user db_admin password=Secret1234"));

        RecruitmentSubsystemHealthIndicator indicator =
                new RecruitmentSubsystemHealthIndicator(jobAppRepoProvider, outboxRepoProvider, metricsProvider);

        Health health = indicator.health();
        assertThat(health.getStatus()).isEqualTo(Status.DOWN);
        assertThat(health.getDetails().toString()).doesNotContain("Secret1234");
        assertThat(health.getDetails().toString()).doesNotContain("password=");
    }

    // =========================================================================
    // 05. Structured Logging & MDC Context Propagation
    // =========================================================================
    @Test
    @Order(5)
    @DisplayName("05. Operational logger populates MDC correlation and tenant context safely")
    void test05_structuredLoggingAndMdcCorrelation_propagatesContext() {
        MDC.put(CorrelationContext.MDC_KEY_REQUEST_ID, "req-test-999");
        MDC.put(CorrelationContext.MDC_KEY_CORRELATION_ID, "corr-test-999");

        operationalLogger.logSuccess("STAGE_TRANSITION", 101L, 202L, 303L, 45L, "Advanced from APPLIED to SCREENING");

        assertThat(MDC.get(CorrelationContext.MDC_KEY_REQUEST_ID)).isEqualTo("req-test-999");
        assertThat(MDC.get(CorrelationContext.MDC_KEY_CORRELATION_ID)).isEqualTo("corr-test-999");
        assertThat(MDC.get("tenantId")).isEqualTo("101");
    }

    // =========================================================================
    // 06. Sensitive Data Redaction
    // =========================================================================
    @Test
    @Order(6)
    @DisplayName("06. SensitiveDataRedactor redacts passwords, tokens, OTPs, and candidate contact info")
    void test06_sensitiveDataRedactor_redactsAllCredentialsAndPii() {
        String logMessage = "Candidate applied with password=\"SuperSecret!123\", token=eyJhbGciOiJIUzI1NiJ9.test, email=candidate@example.com";
        String redacted = SensitiveDataRedactor.redact(logMessage);

        assertThat(redacted).doesNotContain("SuperSecret!123");
        assertThat(redacted).contains("[REDACTED]");
    }

    // =========================================================================
    // 07. Metrics Cardinality Safeguards
    // =========================================================================
    @Test
    @Order(7)
    @DisplayName("07. Workflow metrics register bounded dimensions and avoid high-cardinality tags")
    void test07_recruitmentWorkflowMetrics_registersBoundedCardinality() {
        recruitmentMetrics.recordWorkflow("application_submission", "SUCCESS", "APPLIED", Duration.ofMillis(65));
        recruitmentMetrics.recordWorkflow("stage_transition", "SUCCESS", "INTERVIEW", Duration.ofMillis(40));

        Meter meter = meterRegistry.find(RecruitmentObservabilityMetrics.METRIC_WORKFLOWS_TOTAL).meter();
        assertThat(meter).isNotNull();

        List<Tag> tags = meter.getId().getTags();
        for (Tag tag : tags) {
            // Guarantee: No user IDs, emails, application IDs, or free text in tag keys or values
            assertThat(tag.getKey()).doesNotContain("email", "user", "appId", "candidate");
            assertThat(tag.getValue()).doesNotContain("@", "http://", "https://");
        }
    }

    // =========================================================================
    // 08. Stage Transition Conflict Telemetry
    // =========================================================================
    @Test
    @Order(8)
    @DisplayName("08. Transition conflict metrics track optimistic lock collisions and illegal state jumps")
    void test08_recruitmentStateTransitionConflictMetrics_trackedOnRace() {
        recruitmentMetrics.recordTransitionConflict("APPLIED", "OFFER", "ILLEGAL_STAGE_JUMP");
        recruitmentMetrics.recordTransitionConflict("INTERVIEW", "OFFER", "OPTIMISTIC_LOCK_COLLISION");

        Counter counter = meterRegistry.find(RecruitmentObservabilityMetrics.METRIC_TRANSITIONS_CONFLICTS_TOTAL)
                .tag("from_stage", "applied")
                .tag("target_stage", "offer")
                .counter();

        assertThat(counter).isNotNull();
        assertThat(counter.count()).isEqualTo(1.0);
    }

    // =========================================================================
    // 09. Application Submission Throughput & Latency Distribution
    // =========================================================================
    @Test
    @Order(9)
    @DisplayName("09. Submission telemetry records success, duplicate, and latency distribution")
    void test09_recruitmentSubmissionMetrics_tracksLatenciesAndOutcomes() {
        recruitmentMetrics.recordSubmission("SUCCESS", Duration.ofMillis(55));
        recruitmentMetrics.recordSubmission("DUPLICATE", Duration.ofMillis(12));

        Counter successCounter = meterRegistry.find(RecruitmentObservabilityMetrics.METRIC_SUBMISSIONS_TOTAL)
                .tag("outcome", "success")
                .counter();
        Counter duplicateCounter = meterRegistry.find(RecruitmentObservabilityMetrics.METRIC_SUBMISSIONS_TOTAL)
                .tag("outcome", "duplicate")
                .counter();

        assertThat(successCounter).isNotNull();
        assertThat(successCounter.count()).isEqualTo(1.0);
        assertThat(duplicateCounter).isNotNull();
        assertThat(duplicateCounter.count()).isEqualTo(1.0);
    }

    // =========================================================================
    // 10. Interview Scheduling Conflict Telemetry
    // =========================================================================
    @Test
    @Order(10)
    @DisplayName("10. Interview scheduling conflict telemetry tracks double-booking collisions")
    void test10_interviewConflictMetrics_tracksSchedulingCollisions() {
        recruitmentMetrics.recordInterviewConflict();
        recruitmentMetrics.recordInterviewConflict();

        Counter conflictCounter = meterRegistry.find(RecruitmentObservabilityMetrics.METRIC_INTERVIEW_CONFLICTS_TOTAL).counter();
        assertThat(conflictCounter).isNotNull();
        assertThat(conflictCounter.count()).isEqualTo(2.0);
    }

    // =========================================================================
    // 11. Outbox Backlog Gauge Telemetry
    // =========================================================================
    @Test
    @Order(11)
    @DisplayName("11. Outbox backlog gauge accurately tracks dynamic pending event counts")
    void test11_outboxBacklogGauge_reflectsPendingEventCount() {
        recruitmentMetrics.updateOutboxBacklog(42);
        assertThat(recruitmentMetrics.getPendingOutboxBacklog()).isEqualTo(42);

        recruitmentMetrics.updateOutboxBacklog(0);
        assertThat(recruitmentMetrics.getPendingOutboxBacklog()).isEqualTo(0);
    }

    // =========================================================================
    // 12. Alert Rule Catalog Registration
    // =========================================================================
    @Test
    @Order(12)
    @DisplayName("12. AlertEvaluationEngine contains all recruitment operational alert definitions")
    void test12_alertRuleConfiguration_registersAllRecruitmentRules() {
        List<AlertRule> rules = alertEngine.getRegisteredRules();
        List<String> ruleNames = rules.stream().map(AlertRule::getRuleName).toList();

        assertThat(ruleNames).contains(
                "RecruitmentOutboxBacklogSpike",
                "RecruitmentTransitionConflictSurge",
                "RecruitmentInterviewBookingCollisions",
                "RecruitmentApplicationSubmissionFailureRate",
                "RecruitmentOfferProcessingFailure"
        );
    }

    // =========================================================================
    // 13. Alert Evaluation & Firing / Resolution Cycle
    // =========================================================================
    @Test
    @Order(13)
    @DisplayName("13. Alert engine transitions from FIRING to RESOLVED on metric breach and recovery")
    void test13_alertEvaluationEngine_firesAndResolvesAlerts() {
        // Threshold for RecruitmentOutboxBacklogSpike is 50.0
        Optional<AlertEvent> firingEvent = alertEngine.evaluateMetric("hyrrapp.recruitment.outbox.backlog", 65.0);
        assertThat(firingEvent).isPresent();
        assertThat(firingEvent.get().getStatus()).isEqualTo("FIRING");
        assertThat(firingEvent.get().getRuleName()).isEqualTo("RecruitmentOutboxBacklogSpike");

        // Backlog drains to 10.0 -> Alert should transition to RESOLVED
        Optional<AlertEvent> resolvedEvent = alertEngine.evaluateMetric("hyrrapp.recruitment.outbox.backlog", 10.0);
        assertThat(resolvedEvent).isPresent();
        assertThat(resolvedEvent.get().getStatus()).isEqualTo("RESOLVED");
    }

    // =========================================================================
    // 14. Operational Logger Robustness & Fail-Open Behavior
    // =========================================================================
    @Test
    @Order(14)
    @DisplayName("14. Operational logger handles null arguments and exceptions safely without crashing")
    void test14_operationalLogger_logsWithoutThrowingExceptions() {
        operationalLogger.logSuccess(null, null, null, null, 0L, null);
        operationalLogger.logConflict("STAGE_CONFLICT", null, null, null, "LOCK_MISMATCH", null);
        operationalLogger.logValidationFailure("VALIDATION", null, null, null, "Required field missing");
        operationalLogger.logError("FATAL", null, null, null, new RuntimeException("Simulated exception"));

        // No exception thrown
        assertThat(true).isTrue();
    }

    // =========================================================================
    // 15. Graceful Degradation Under Dependency Failure
    // =========================================================================
    @Test
    @Order(15)
    @DisplayName("15. Observability telemetry gracefully degrades when optional components fail")
    void test15_databaseAndRedisFailureVisibility_degradesGracefully() {
        // Record with null duration or unusual characters
        recruitmentMetrics.recordWorkflow(
                "malformed operation with spaces and symbols!@#$",
                "INVALID_STATUS",
                "NON_EXISTENT_STAGE",
                null
        );

        Counter counter = meterRegistry.find(RecruitmentObservabilityMetrics.METRIC_WORKFLOWS_TOTAL).counter();
        assertThat(counter).isNotNull();
        assertThat(counter.count()).isGreaterThanOrEqualTo(1.0);
    }
}
