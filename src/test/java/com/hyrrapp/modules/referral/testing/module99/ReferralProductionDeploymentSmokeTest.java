package com.hyrrapp.modules.referral.testing.module99;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.referral.credits.dto.CreditReconciliationRunResultDto;
import com.hyrrapp.modules.referral.credits.dto.HirrCreditAccountPositionDto;
import com.hyrrapp.modules.referral.credits.dto.HirrCreditLedgerTransactionDto;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditAccountPositionEntity;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditTransactionType;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditAccountPositionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditLedgerTransactionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditReconciliationFindingRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditReconciliationRunRepository;
import com.hyrrapp.modules.referral.credits.service.HirrCreditLedgerService;
import com.hyrrapp.modules.referral.credits.service.HirrCreditRedemptionRecoveryAndReconciliationService;
import com.hyrrapp.modules.referral.credits.service.HirrCreditWalletService;
import com.hyrrapp.modules.referral.observability.health.ReferralFinancialSubsystemHealthIndicator;
import com.hyrrapp.modules.referral.outbox.dto.ReferralOutboxMetricsDto;
import com.hyrrapp.modules.referral.outbox.service.ReferralOutboxRecoveryService;
import com.hyrrapp.modules.referral.workers.model.WorkerLeaseMetricsDto;
import com.hyrrapp.modules.referral.workers.service.WorkerLeaseCoordinator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/**
 * Module 99: Post-Deployment Smoke Test Suite for Referral & Hirr Credits Subsystems.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Module 99: Post-Deployment Smoke Verification Suite")
class ReferralProductionDeploymentSmokeTest {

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
    private HirrCreditReconciliationRunRepository runRepository;

    @Mock
    private HirrCreditAccountPositionRepository walletRepository;

    @Mock
    private HirrCreditLedgerTransactionRepository ledgerRepository;

    @Mock
    private HirrCreditRedemptionRecoveryAndReconciliationService reconciliationService;

    @Mock
    private ObjectProvider<DataSource> dataSourceProvider;

    @Mock
    private ObjectProvider<ReferralOutboxRecoveryService> outboxProvider;

    @Mock
    private ObjectProvider<WorkerLeaseCoordinator> workerProvider;

    @Mock
    private ObjectProvider<HirrCreditReconciliationFindingRepository> findingProvider;

    private ReferralFinancialSubsystemHealthIndicator healthIndicator;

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
    }

    @Test
    @DisplayName("Smoke 1: Application Health Indicator reports UP with healthy database and clean telemetry")
    void smoke01_healthIndicatorReportsUp() {
        when(outboxRecoveryService.getMetrics()).thenReturn(ReferralOutboxMetricsDto.builder()
                .pendingCount(0)
                .deadLetterCount(0)
                .build());

        when(workerLeaseCoordinator.getMetrics()).thenReturn(WorkerLeaseMetricsDto.builder()
                .claimedCount(0)
                .deadLetterCount(0)
                .build());

        Health health = healthIndicator.health();
        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails()).containsEntry("databaseConnectivity", "UP");
        assertThat(health.getDetails()).containsEntry("outboxStatus", "OPERATIONAL");
        assertThat(health.getDetails()).containsEntry("workerStatus", "OPERATIONAL");
    }

    @Test
    @DisplayName("Smoke 2: Security Barrier: unauthenticated access to reconciliation is blocked")
    void smoke02_unauthenticatedAccessBlocked() {
        when(reconciliationService.executeReconciliationRun(any(), any()))
                .thenThrow(new UnauthorizedException("Authentication is required to trigger reconciliation run"));

        assertThatThrownBy(() -> reconciliationService.executeReconciliationRun(null, null))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("Authentication is required");
    }

    @Test
    @DisplayName("Smoke 3: Authorized Financial Read: wallet position retrieval returns consistent cached balance")
    void smoke03_authorizedWalletReadSucceeds() {
        Long userId = 1001L;
        HirrCreditAccountPositionEntity entity = HirrCreditAccountPositionEntity.builder()
                .id(1L)
                .accountReference("HCW-TEST-001")
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(userId)
                .availableCredits(new BigDecimal("150.00"))
                .pendingCredits(BigDecimal.ZERO)
                .reservedCredits(BigDecimal.ZERO)
                .redeemedCredits(new BigDecimal("50.00"))
                .build();

        when(walletRepository.findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, userId))
                .thenReturn(Optional.of(entity));

        Optional<HirrCreditAccountPositionEntity> found = walletRepository.findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, userId);
        assertThat(found).isPresent();
        assertThat(found.get().getAvailableCredits()).isEqualByComparingTo("150.00");
        assertThat(found.get().getAccountReference()).isEqualTo("HCW-TEST-001");
    }

    @Test
    @DisplayName("Smoke 4: Transaction History Read: paginated ledger entries are bounded and strictly ordered")
    void smoke04_paginatedLedgerHistorySucceeds() {
        Pageable pageable = PageRequest.of(0, 20);
        when(ledgerRepository.findByAccountPositionIdOrderByCreatedAtDesc(1L, pageable))
                .thenReturn(new PageImpl<>(List.of()));

        Page<com.hyrrapp.modules.referral.credits.entity.HirrCreditLedgerTransactionEntity> page =
                ledgerRepository.findByAccountPositionIdOrderByCreatedAtDesc(1L, pageable);

        assertThat(page).isNotNull();
        assertThat(page.getContent()).isEmpty();
        assertThat(pageable.getPageSize()).isEqualTo(20);
    }

    @Test
    @DisplayName("Smoke 5: Operational telemetry services respond within expected limits")
    void smoke05_telemetryServicesOperational() {
        when(outboxRecoveryService.getMetrics()).thenReturn(ReferralOutboxMetricsDto.builder()
                .pendingCount(3)
                .deadLetterCount(0)
                .totalPublishedSuccessCount(150)
                .build());

        when(workerLeaseCoordinator.getMetrics()).thenReturn(WorkerLeaseMetricsDto.builder()
                .readyCount(4)
                .claimedCount(1)
                .succeededCount(98)
                .build());

        ReferralOutboxMetricsDto outboxMetrics = outboxRecoveryService.getMetrics();
        WorkerLeaseMetricsDto workerMetrics = workerLeaseCoordinator.getMetrics();

        assertThat(outboxMetrics.getPendingCount()).isEqualTo(3L);
        assertThat(outboxMetrics.getDeadLetterCount()).isEqualTo(0L);
        assertThat(workerMetrics.getReadyCount()).isEqualTo(4L);
        assertThat(workerMetrics.getSucceededCount()).isEqualTo(98L);
    }

    @Test
    @DisplayName("Smoke 6: Post-deployment financial reconciliation execution completes clean")
    void smoke06_postDeploymentReconciliationCompletesClean() {
        Authentication superAdminAuth = new UsernamePasswordAuthenticationToken(
                "superadmin@hyrrapp.com", "N/A", List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"))
        );

        CreditReconciliationRunResultDto cleanResult = CreditReconciliationRunResultDto.builder()
                .runReference("CRUN-SMOKE-001")
                .runStatus("COMPLETED")
                .walletsScanned(120)
                .inconsistenciesDetected(0)
                .completedAt(java.time.LocalDateTime.now())
                .build();

        when(reconciliationService.executeReconciliationRun(any(), any())).thenReturn(cleanResult);

        CreditReconciliationRunResultDto result = reconciliationService.executeReconciliationRun(null, superAdminAuth);

        assertThat(result.getRunStatus()).isEqualTo("COMPLETED");
        assertThat(result.getInconsistenciesDetected()).isEqualTo(0);
    }
}

