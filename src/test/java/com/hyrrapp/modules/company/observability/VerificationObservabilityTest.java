package com.hyrrapp.modules.company.observability;

import com.hyrrapp.config.CorrelationContext;
import com.hyrrapp.config.CorrelationFilter;
import com.hyrrapp.config.RateLimitService;
import com.hyrrapp.modules.company.controller.VerificationOperationalHealthController;
import com.hyrrapp.modules.company.dto.VerificationAlertStatusDto;
import com.hyrrapp.modules.company.dto.VerificationOperationalHealthDto;
import com.hyrrapp.modules.company.entity.VerificationJobStatus;
import com.hyrrapp.modules.company.health.CompanyVerificationHealthIndicator;
import com.hyrrapp.modules.company.health.VerificationBackgroundJobHealthIndicator;
import com.hyrrapp.modules.company.health.VerificationSyncHealthIndicator;
import com.hyrrapp.modules.company.metrics.VerificationMetrics;
import com.hyrrapp.modules.company.repository.CompanyVerificationCaseRepository;
import com.hyrrapp.modules.company.repository.CompanyVerificationSyncEventRepository;
import com.hyrrapp.modules.company.repository.VerificationBackgroundJobRepository;
import com.hyrrapp.modules.company.service.VerificationOperationalHealthService;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.slf4j.MDC;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 29: Performance, Observability, Monitoring & Operational Health Tests")
class VerificationObservabilityTest {

    @Mock
    private VerificationBackgroundJobRepository jobRepository;

    @Mock
    private CompanyVerificationCaseRepository caseRepository;

    @Mock
    private CompanyVerificationSyncEventRepository syncEventRepository;

    @Mock
    private RateLimitService rateLimitService;

    @Mock
    private DataSource dataSource;

    @Mock
    private JdbcTemplate jdbcTemplate;

    private MeterRegistry meterRegistry;
    private VerificationMetrics verificationMetrics;
    private VerificationOperationalHealthService healthService;
    private VerificationOperationalHealthController healthController;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        verificationMetrics = new VerificationMetrics(meterRegistry);

        healthService = new VerificationOperationalHealthService(
                dataSource,
                jdbcTemplate,
                jobRepository,
                caseRepository,
                syncEventRepository,
                rateLimitService,
                verificationMetrics
        );

        healthController = new VerificationOperationalHealthController(healthService);
    }

    @Nested
    @DisplayName("Health Indicators & Readiness Tests")
    class HealthIndicatorTests {

        @Test
        @DisplayName("Background job health indicator reports UP when queue is healthy")
        void testBackgroundJobHealthIndicatorHealthy() {
            when(jobRepository.countByStatus(VerificationJobStatus.QUEUED)).thenReturn(5L);
            when(jobRepository.countByStatus(VerificationJobStatus.PROCESSING)).thenReturn(2L);
            when(jobRepository.countByStatus(VerificationJobStatus.RETRY_WAIT)).thenReturn(1L);
            when(jobRepository.countByStatus(VerificationJobStatus.DEAD_LETTERED)).thenReturn(0L);
            when(jobRepository.findOldestPendingScheduledAt()).thenReturn(Optional.of(LocalDateTime.now().minusSeconds(30)));

            VerificationBackgroundJobHealthIndicator indicator = new VerificationBackgroundJobHealthIndicator(jobRepository);
            Health health = indicator.health();

            assertThat(health.getStatus()).isEqualTo(Status.UP);
            assertThat(health.getDetails()).containsEntry("queuedJobs", 5L);
            assertThat(health.getDetails()).containsEntry("deadLetterJobs", 0L);
            assertThat(health.getDetails()).containsEntry("queueHealth", "HEALTHY");
        }

        @Test
        @DisplayName("Background job health indicator reports DEGRADED when jobs are stale or dead-letters high")
        void testBackgroundJobHealthIndicatorDegraded() {
            when(jobRepository.countByStatus(VerificationJobStatus.QUEUED)).thenReturn(100L);
            when(jobRepository.countByStatus(VerificationJobStatus.DEAD_LETTERED)).thenReturn(60L);
            when(jobRepository.findOldestPendingScheduledAt()).thenReturn(Optional.of(LocalDateTime.now().minusSeconds(1200))); // 20m

            VerificationBackgroundJobHealthIndicator indicator = new VerificationBackgroundJobHealthIndicator(jobRepository);
            Health health = indicator.health();

            assertThat(health.getStatus().getCode()).isEqualTo("DEGRADED");
            assertThat(health.getDetails()).containsEntry("deadLetterJobs", 60L);
            assertThat(health.getDetails()).containsEntry("queueHealth", "DEGRADED");
        }

        @Test
        @DisplayName("Background job health indicator reports DOWN when repository query throws exception")
        void testBackgroundJobHealthIndicatorDatabaseError() {
            when(jobRepository.countByStatus(any())).thenThrow(new RuntimeException("Connection refused"));

            VerificationBackgroundJobHealthIndicator indicator = new VerificationBackgroundJobHealthIndicator(jobRepository);
            Health health = indicator.health();

            assertThat(health.getStatus()).isEqualTo(Status.DOWN);
            assertThat(health.getDetails()).containsKey("error");
        }

        @Test
        @DisplayName("Sync health indicator reports UP when sync ledger repository is accessible")
        void testSyncHealthIndicatorHealthy() {
            when(syncEventRepository.count()).thenReturn(142L);

            VerificationSyncHealthIndicator indicator = new VerificationSyncHealthIndicator(syncEventRepository);
            Health health = indicator.health();

            assertThat(health.getStatus()).isEqualTo(Status.UP);
            assertThat(health.getDetails()).containsEntry("syncLedgerRecords", 142L);
            assertThat(health.getDetails()).containsEntry("syncEngine", "OPERATIONAL");
        }

        @Test
        @DisplayName("Composite company verification health indicator reflects rate-limiting fallback")
        void testCompositeHealthIndicatorFallbackMode() {
            when(caseRepository.count()).thenReturn(350L);
            when(rateLimitService.isDegraded()).thenReturn(true);

            CompanyVerificationHealthIndicator indicator = new CompanyVerificationHealthIndicator(caseRepository, rateLimitService);
            Health health = indicator.health();

            assertThat(health.getStatus().getCode()).isEqualTo("DEGRADED");
            assertThat(health.getDetails()).containsEntry("rateLimitingMode", "LOCAL_FALLBACK");
            assertThat(health.getDetails()).containsEntry("totalCasesManaged", 350L);
        }
    }

    @Nested
    @DisplayName("Micrometer Metrics & Tag Cardinality Safety Tests")
    class MetricsAndCardinalityTests {

        @Test
        @DisplayName("Verification metrics increment counters for application lifecycle operations")
        void testCaseCounters() {
            verificationMetrics.recordCaseSubmitted();
            verificationMetrics.recordCaseApproved();
            verificationMetrics.recordCaseApproved();
            verificationMetrics.recordCaseRejected();
            verificationMetrics.recordCaseCorrections();
            verificationMetrics.recordCaseResubmitted();

            Map<String, Object> snapshot = verificationMetrics.getSnapshot();
            assertThat(snapshot.get("submittedCases")).isEqualTo(1L);
            assertThat(snapshot.get("approvedCases")).isEqualTo(2L);
            assertThat(snapshot.get("rejectedCases")).isEqualTo(1L);
            assertThat(snapshot.get("correctionsRequested")).isEqualTo(1L);
            assertThat(snapshot.get("resubmittedCases")).isEqualTo(1L);
        }

        @Test
        @DisplayName("Metric tags strictly reject unbounded values and normalize to allowed set")
        void testTagCardinalitySafety() {
            // Attempt to pass arbitrary user ID, email, or URL into transition tags
            verificationMetrics.recordCaseTransition(
                    "user_12345@domain.com/path?token=secret",
                    "MALICIOUS_TAG_INJECTION'; DROP TABLE cases;--",
                    "UNKNOWN_OUTCOME"
            );

            // Verify meter registry does NOT have raw malicious string as tag
            Counter counter = meterRegistry.find(VerificationMetrics.METRIC_CASES_TRANSITIONS)
                    .tag("outcome", "UNKNOWN")
                    .counter();

            assertThat(counter).isNotNull();
            assertThat(counter.count()).isEqualTo(1.0);
        }

        @Test
        @DisplayName("Job execution metrics record duration timer and outcome counter")
        void testJobExecutionMetrics() {
            verificationMetrics.recordJobExecution("SLA_DEADLINE_EVALUATION", "SUCCESS", 125L);
            verificationMetrics.recordJobExecution("STATUS_SYNC", "RETRY", 450L);
            verificationMetrics.recordJobExecution("EMAIL_NOTIFICATION", "DEAD_LETTER", 80L);

            Timer timer = meterRegistry.find(VerificationMetrics.METRIC_JOBS_DURATION)
                    .tag("job_type", "SLA_DEADLINE_EVALUATION")
                    .tag("outcome", "SUCCESS")
                    .timer();

            assertThat(timer).isNotNull();
            assertThat(timer.count()).isEqualTo(1L);
            assertThat(timer.totalTime(java.util.concurrent.TimeUnit.MILLISECONDS)).isGreaterThanOrEqualTo(120.0);

            Counter deadLetterCounter = meterRegistry.find(VerificationMetrics.METRIC_JOBS_PROCESSED)
                    .tag("outcome", "DEAD_LETTER")
                    .counter();
            assertThat(deadLetterCounter).isNotNull();
            assertThat(deadLetterCounter.count()).isEqualTo(1.0);
        }

        @Test
        @DisplayName("Bulk operations and export metrics record counts and durations correctly")
        void testBulkAndExportMetrics() {
            verificationMetrics.recordBulkOperation("APPROVE", "SUCCESS", 230L);
            verificationMetrics.recordBulkItems("APPROVE", "SUCCESS", 15);
            verificationMetrics.recordExportGenerated("CSV", "SUCCESS", 85L);

            Counter bulkItemsCounter = meterRegistry.find(VerificationMetrics.METRIC_BULK_ITEMS)
                    .tag("action", "APPROVE")
                    .counter();
            assertThat(bulkItemsCounter).isNotNull();
            assertThat(bulkItemsCounter.count()).isEqualTo(15.0);

            Counter exportCounter = meterRegistry.find(VerificationMetrics.METRIC_EXPORTS_GENERATED)
                    .tag("format", "CSV")
                    .counter();
            assertThat(exportCounter).isNotNull();
            assertThat(exportCounter.count()).isEqualTo(1.0);
        }
    }

    @Nested
    @DisplayName("Structured Logging & Correlation Context Tests")
    class CorrelationContextTests {

        @Test
        @DisplayName("CorrelationFilter accepts valid incoming X-Request-ID and propagates to response and MDC")
        void testValidIncomingCorrelationId() throws Exception {
            CorrelationFilter filter = new CorrelationFilter();

            HttpServletRequest request = mock(HttpServletRequest.class);
            HttpServletResponse response = mock(HttpServletResponse.class);
            FilterChain filterChain = mock(FilterChain.class);

            String clientReqId = "req-custom-client-12345678";
            when(request.getHeader("X-Request-ID")).thenReturn(clientReqId);
            when(request.getRemoteAddr()).thenReturn("127.0.0.1");

            doAnswer(invocation -> {
                assertThat(MDC.get("requestId")).isEqualTo(clientReqId);
                assertThat(MDC.get("correlationId")).isEqualTo(clientReqId);
                return null;
            }).when(filterChain).doFilter(any(), any());

            filter.doFilter(request, response, filterChain);

            verify(response).setHeader("X-Request-ID", clientReqId);
            verify(response).setHeader("X-Correlation-ID", clientReqId);

            // Context must be cleared after filter completion
            assertThat(MDC.get("requestId")).isNull();
            assertThat(MDC.get("correlationId")).isNull();
        }

        @Test
        @DisplayName("CorrelationFilter rejects unsafe header and replaces with safe UUID")
        void testUnsafeCorrelationIdSanitized() throws Exception {
            CorrelationFilter filter = new CorrelationFilter();

            HttpServletRequest request = mock(HttpServletRequest.class);
            HttpServletResponse response = mock(HttpServletResponse.class);
            FilterChain filterChain = mock(FilterChain.class);

            String maliciousHeader = "invalid/id\nnewline\rCRLF; injection";
            when(request.getHeader("X-Request-ID")).thenReturn(maliciousHeader);
            when(request.getRemoteAddr()).thenReturn("127.0.0.1");

            ArgumentCaptor<String> headerCaptor = ArgumentCaptor.forClass(String.class);

            filter.doFilter(request, response, filterChain);

            verify(response, atLeastOnce()).setHeader(eq("X-Request-ID"), headerCaptor.capture());
            String generatedId = headerCaptor.getValue();

            assertThat(generatedId).isNotEqualTo(maliciousHeader);
            assertThat(generatedId).matches("^[a-zA-Z0-9\\-]{36}$"); // standard UUID format
        }

        @Test
        @DisplayName("CorrelationContext executes runWithCorrelation across asynchronous boundary")
        void testRunWithCorrelationAsync() {
            String asyncCorrelationId = "async-job-corr-998877";

            CorrelationContext.runWithCorrelation(asyncCorrelationId, () -> {
                assertThat(CorrelationContext.getCorrelationId()).isEqualTo(asyncCorrelationId);
                assertThat(MDC.get(CorrelationContext.MDC_KEY_CORRELATION_ID)).isEqualTo(asyncCorrelationId);
            });

            // Guaranteed cleanup
            assertThat(CorrelationContext.getCorrelationId()).isEmpty();
            assertThat(MDC.get(CorrelationContext.MDC_KEY_CORRELATION_ID)).isNull();
        }
    }

    @Nested
    @DisplayName("Operational Health Controller & Alert Rule Tests")
    class OperationalAlertAndControllerTests {

        @Test
        @DisplayName("Operational health snapshot computes overall status and connection pool")
        void testOperationalHealthSnapshot() {
            when(jdbcTemplate.queryForObject("SELECT 1", Integer.class)).thenReturn(1);
            when(jobRepository.countByStatus(VerificationJobStatus.QUEUED)).thenReturn(10L);
            when(jobRepository.countByStatus(VerificationJobStatus.PROCESSING)).thenReturn(2L);
            when(jobRepository.countByStatus(VerificationJobStatus.RETRY_WAIT)).thenReturn(1L);
            when(jobRepository.countByStatus(VerificationJobStatus.DEAD_LETTERED)).thenReturn(0L);
            when(rateLimitService.isDegraded()).thenReturn(false);

            ResponseEntity<?> response = healthController.getOperationalHealth();
            assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();

            VerificationOperationalHealthDto body = (VerificationOperationalHealthDto) ((com.hyrrapp.common.api.ApiResponse<?>) response.getBody()).getData();
            assertThat(body.getOverallStatus()).isEqualTo("HEALTHY");
            assertThat(body.getDatabaseStatus()).isEqualTo("UP");
            assertThat(body.getBackgroundJobs()).containsEntry("queued", 10L);
            assertThat(body.getRateLimiter()).containsEntry("status", "OPERATIONAL");
        }

        @Test
        @DisplayName("Alert rules evaluate triggers on job queue backlog and dead letters")
        void testAlertRulesEvaluation() {
            when(jobRepository.countByStatus(VerificationJobStatus.QUEUED)).thenReturn(650L); // >= 500 triggers WARNING
            when(jobRepository.countByStatus(VerificationJobStatus.DEAD_LETTERED)).thenReturn(15L); // >= 10 triggers CRITICAL
            when(jobRepository.findOldestPendingScheduledAt()).thenReturn(Optional.of(LocalDateTime.now().minusSeconds(1000))); // >= 900s triggers CRITICAL
            when(rateLimitService.isDegraded()).thenReturn(false);

            ResponseEntity<?> response = healthController.getAlertStatus();
            assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();

            VerificationAlertStatusDto alertStatus = (VerificationAlertStatusDto) ((com.hyrrapp.common.api.ApiResponse<?>) response.getBody()).getData();
            assertThat(alertStatus.getTriggeredCount()).isGreaterThanOrEqualTo(3);
            assertThat(alertStatus.getSystemStatus()).isEqualTo("CRITICAL_ATTENTION_REQUIRED");

            List<VerificationAlertStatusDto.AlertRuleEvaluation> evals = alertStatus.getEvaluations();
            assertThat(evals).anyMatch(e -> e.getRuleName().equals("VERIFICATION_JOB_QUEUE_BACKLOG") && "TRIGGERED".equals(e.getStatus()));
            assertThat(evals).anyMatch(e -> e.getRuleName().equals("VERIFICATION_JOB_OLDEST_PENDING") && "TRIGGERED".equals(e.getStatus()));
            assertThat(evals).anyMatch(e -> e.getRuleName().equals("VERIFICATION_DEAD_LETTER_GROWTH") && "TRIGGERED".equals(e.getStatus()));
        }

        @Test
        @DisplayName("Operational metrics endpoint returns low-cardinality counter snapshot")
        void testOperationalMetricsEndpoint() {
            verificationMetrics.recordCaseSubmitted();
            verificationMetrics.recordCaseApproved();

            ResponseEntity<?> response = healthController.getOperationalMetrics();
            assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();

            Map<?, ?> metrics = (Map<?, ?>) ((com.hyrrapp.common.api.ApiResponse<?>) response.getBody()).getData();
            assertThat(metrics.get("submittedCases")).isEqualTo(1L);
            assertThat(metrics.get("approvedCases")).isEqualTo(1L);
        }
    }
}
