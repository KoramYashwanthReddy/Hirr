package com.hyrrapp.modules.referral.testing.module99;

import com.hyrrapp.modules.referral.credits.enums.CreditReconciliationFindingStatus;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditReconciliationFindingRepository;
import com.hyrrapp.modules.referral.observability.health.ReferralFinancialSubsystemHealthIndicator;
import com.hyrrapp.modules.referral.observability.metrics.ReferralFinancialMetricsService;
import com.hyrrapp.modules.referral.outbox.dto.ReferralOutboxMetricsDto;
import com.hyrrapp.modules.referral.outbox.service.ReferralOutboxRecoveryService;
import com.hyrrapp.modules.referral.workers.model.WorkerLeaseMetricsDto;
import com.hyrrapp.modules.referral.workers.service.WorkerLeaseCoordinator;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/**
 * Module 99: Production Observability, Health Indicators, and Financial Metrics Verification Suite.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Module 99: Production Observability & Health Verification Suite")
class ReferralProductionObservabilityAndHealthTest {

    @Mock
    private DataSource dataSource;

    @Mock
    private Connection connection;

    @Mock
    private ReferralOutboxRecoveryService outboxRecoveryService;

    @Mock
    private WorkerLeaseCoordinator workerLeaseCoordinator;

    @Mock
    private HirrCreditReconciliationFindingRepository findingRepository;

    @Mock
    private ObjectProvider<DataSource> dataSourceProvider;

    @Mock
    private ObjectProvider<ReferralOutboxRecoveryService> outboxProvider;

    @Mock
    private ObjectProvider<WorkerLeaseCoordinator> workerProvider;

    @Mock
    private ObjectProvider<HirrCreditReconciliationFindingRepository> findingProvider;

    private ReferralFinancialSubsystemHealthIndicator healthIndicator;
    private ReferralFinancialMetricsService metricsService;
    private SimpleMeterRegistry meterRegistry;

    @BeforeEach
    void setUp() throws SQLException {
        lenient().when(dataSourceProvider.getIfAvailable()).thenReturn(dataSource);
        lenient().when(outboxProvider.getIfAvailable()).thenReturn(outboxRecoveryService);
        lenient().when(workerProvider.getIfAvailable()).thenReturn(workerLeaseCoordinator);
        lenient().when(findingProvider.getIfAvailable()).thenReturn(findingRepository);

        lenient().when(dataSource.getConnection()).thenReturn(connection);
        lenient().when(connection.isValid(anyInt())).thenReturn(true);

        healthIndicator = new ReferralFinancialSubsystemHealthIndicator(
                dataSourceProvider,
                outboxProvider,
                workerProvider,
                findingProvider
        );

        meterRegistry = new SimpleMeterRegistry();
        metricsService = new ReferralFinancialMetricsService(new ObjectProvider<>() {
            @Override
            public MeterRegistry getIfAvailable() {
                return meterRegistry;
            }

            @Override
            public MeterRegistry getObject() {
                return meterRegistry;
            }

            @Override
            public MeterRegistry getObject(Object... args) {
                return meterRegistry;
            }

            @Override
            public MeterRegistry getIfUnique() {
                return meterRegistry;
            }
        });
    }

    @Test
    @DisplayName("Health indicator returns UP when database, outbox, workers, and reconciliation are clean")
    void testHealthIndicatorReturnsUpUnderCleanConditions() {
        when(outboxRecoveryService.getMetrics()).thenReturn(ReferralOutboxMetricsDto.builder()
                .pendingCount(5)
                .deadLetterCount(0)
                .oldestUnpublishedAgeSeconds(12L)
                .build());

        when(workerLeaseCoordinator.getMetrics()).thenReturn(WorkerLeaseMetricsDto.builder()
                .claimedCount(2)
                .deadLetterCount(0)
                .totalRecoveredLeases(0)
                .build());

        when(findingRepository.countByResolutionStatus(CreditReconciliationFindingStatus.OPEN)).thenReturn(0L);
        when(findingRepository.countByResolutionStatus(CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED)).thenReturn(0L);

        Health health = healthIndicator.health();

        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails()).containsEntry("databaseConnectivity", "UP");
        assertThat(health.getDetails()).containsEntry("outboxStatus", "OPERATIONAL");
        assertThat(health.getDetails()).containsEntry("workerStatus", "OPERATIONAL");
        assertThat(health.getDetails()).containsEntry("reconciliationStatus", "CLEAN");
        assertThat(health.getDetails()).containsEntry("openDiscrepanciesCount", 0L);
    }

    @Test
    @DisplayName("Health indicator returns DOWN when database connection fails")
    void testHealthIndicatorReturnsDownOnDatabaseFailure() throws SQLException {
        when(connection.isValid(anyInt())).thenReturn(false);

        Health health = healthIndicator.health();

        assertThat(health.getStatus()).isEqualTo(Status.DOWN);
        assertThat(health.getDetails()).containsEntry("databaseConnectivity", "DOWN");
    }

    @Test
    @DisplayName("Health indicator returns DEGRADED when dead-letter outbox events exist")
    void testHealthIndicatorReturnsDegradedOnOutboxDeadLetters() {
        when(outboxRecoveryService.getMetrics()).thenReturn(ReferralOutboxMetricsDto.builder()
                .pendingCount(10)
                .deadLetterCount(3)
                .oldestUnpublishedAgeSeconds(3600L)
                .build());

        when(workerLeaseCoordinator.getMetrics()).thenReturn(WorkerLeaseMetricsDto.builder()
                .claimedCount(1)
                .deadLetterCount(0)
                .totalRecoveredLeases(0)
                .build());

        when(findingRepository.countByResolutionStatus(CreditReconciliationFindingStatus.OPEN)).thenReturn(0L);
        when(findingRepository.countByResolutionStatus(CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED)).thenReturn(0L);

        Health health = healthIndicator.health();

        assertThat(health.getStatus().getCode()).isEqualTo("DEGRADED");
        assertThat(health.getDetails()).containsEntry("outboxDeadLetterCount", 3L);
        assertThat(health.getDetails()).containsEntry("outboxStatus", "DEGRADED");
    }

    @Test
    @DisplayName("Health indicator returns DEGRADED when unresolved financial discrepancies exceed threshold")
    void testHealthIndicatorReturnsDegradedOnHighDiscrepancies() {
        when(outboxRecoveryService.getMetrics()).thenReturn(ReferralOutboxMetricsDto.builder()
                .pendingCount(2)
                .deadLetterCount(0)
                .build());

        when(workerLeaseCoordinator.getMetrics()).thenReturn(WorkerLeaseMetricsDto.builder()
                .claimedCount(1)
                .deadLetterCount(0)
                .build());

        when(findingRepository.countByResolutionStatus(CreditReconciliationFindingStatus.OPEN)).thenReturn(25L);
        when(findingRepository.countByResolutionStatus(CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED)).thenReturn(5L);

        Health health = healthIndicator.health();

        assertThat(health.getStatus().getCode()).isEqualTo("DEGRADED");
        assertThat(health.getDetails()).containsEntry("openDiscrepanciesCount", 25L);
        assertThat(health.getDetails()).containsEntry("reconciliationStatus", "ACTION_REQUIRED");
    }

    @Test
    @DisplayName("Metrics service records credit issuance and consumption counters accurately")
    void testMetricsServiceRecordsFinancialCounters() {
        metricsService.recordCreditIssuance("REFERRAL_CREDIT_AWARD", new BigDecimal("100.00"));
        metricsService.recordCreditIssuance("REFERRAL_CREDIT_AWARD", new BigDecimal("50.00"));
        metricsService.recordCreditConsumption("JOB_APPLICATION_CREDIT", new BigDecimal("30.00"));

        double issuedTotal = meterRegistry.get("hirr.credits.issuance.count")
                .tag("type", "REFERRAL_CREDIT_AWARD")
                .counter()
                .count();

        double consumedTotal = meterRegistry.get("hirr.credits.consumption.count")
                .tag("type", "JOB_APPLICATION_CREDIT")
                .counter()
                .count();

        assertThat(issuedTotal).isEqualTo(150.0);
        assertThat(consumedTotal).isEqualTo(30.0);
    }

    @Test
    @DisplayName("Metrics service accurately tracks outbox backlog and open discrepancies via gauges")
    void testMetricsServiceTracksGauges() {
        metricsService.updateOutboxBacklog(42);
        metricsService.updateOpenDiscrepancies(7);

        assertThat(metricsService.getOutboxBacklog()).isEqualTo(42);
        assertThat(metricsService.getOpenDiscrepancies()).isEqualTo(7);

        double backlogGaugeVal = meterRegistry.get("hirr.referral.outbox.backlog").gauge().value();
        double discrepanciesGaugeVal = meterRegistry.get("hirr.credits.reconciliation.discrepancies").gauge().value();

        assertThat(backlogGaugeVal).isEqualTo(42.0);
        assertThat(discrepanciesGaugeVal).isEqualTo(7.0);
    }

    @Test
    @DisplayName("Metrics service records reconciliation execution duration timer")
    void testMetricsServiceRecordsTimer() {
        metricsService.recordReconciliationDuration(1250);

        long count = meterRegistry.get("hirr.credits.reconciliation.duration").timer().count();
        double totalTimeMs = meterRegistry.get("hirr.credits.reconciliation.duration").timer().totalTime(java.util.concurrent.TimeUnit.MILLISECONDS);

        assertThat(count).isEqualTo(1L);
        assertThat(totalTimeMs).isEqualTo(1250.0);
    }
}

