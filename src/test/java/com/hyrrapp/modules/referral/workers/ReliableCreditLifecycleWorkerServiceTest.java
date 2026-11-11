package com.hyrrapp.modules.referral.workers;

import com.hyrrapp.modules.referral.credits.dto.CreditExpirationSweepResultDto;
import com.hyrrapp.modules.referral.credits.dto.CreditLifecycleSweepRequest;
import com.hyrrapp.modules.referral.credits.dto.CreditMaturationSweepResultDto;
import com.hyrrapp.modules.referral.credits.dto.ReservationExpirationSweepResultDto;
import com.hyrrapp.modules.referral.credits.service.HirrCreditLifecycleService;
import com.hyrrapp.modules.referral.credits.service.HirrCreditReservationService;
import com.hyrrapp.modules.referral.maturation.dto.BatchMaturationExecutionSummaryDto;
import com.hyrrapp.modules.referral.maturation.service.ReferralRewardMaturationService;
import com.hyrrapp.modules.referral.superadmin.killswitch.service.ReferralEmergencyControlService;
import com.hyrrapp.modules.referral.workers.config.WorkerCoordinationProperties;
import com.hyrrapp.modules.referral.workers.enums.WorkerType;
import com.hyrrapp.modules.referral.workers.model.WorkerClaim;
import com.hyrrapp.modules.referral.workers.model.WorkerExecutionSummaryDto;
import com.hyrrapp.modules.referral.workers.service.ReliableCreditLifecycleWorkerService;
import com.hyrrapp.modules.referral.workers.service.WorkerLeaseCoordinator;
import com.hyrrapp.modules.referral.workers.service.impl.ReliableCreditLifecycleWorkerServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 93: Reliable Credit Lifecycle Worker Service Unit Tests")
class ReliableCreditLifecycleWorkerServiceTest {

    @Mock
    private WorkerLeaseCoordinator leaseCoordinator;

    @Mock
    private HirrCreditLifecycleService creditLifecycleService;

    @Mock
    private HirrCreditReservationService reservationService;

    @Mock
    private ReferralRewardMaturationService rewardMaturationService;

    @Mock
    private ObjectProvider<ReferralEmergencyControlService> emergencyControlServiceProvider;

    @Mock
    private ReferralEmergencyControlService emergencyControlService;

    private WorkerCoordinationProperties properties;
    private ReliableCreditLifecycleWorkerService workerService;

    @BeforeEach
    void setUp() {
        properties = new WorkerCoordinationProperties();
        properties.setEnabled(true);
        properties.setLeaderLeaseSeconds(300);
        properties.setMaturationBatchSize(50);
        properties.setExpirationBatchSize(50);
        properties.setReservationBatchSize(50);

        lenient().when(emergencyControlServiceProvider.getIfAvailable()).thenReturn(emergencyControlService);

        workerService = new ReliableCreditLifecycleWorkerServiceImpl(
                leaseCoordinator,
                creditLifecycleService,
                reservationService,
                rewardMaturationService,
                emergencyControlServiceProvider,
                properties
        );
    }

    @Test
    @DisplayName("executeCoordinatedMaturationSweep acquires leader lease, executes sweep, and completes claim")
    void testExecuteCoordinatedMaturationSweepSuccess() {
        when(emergencyControlService.isBackgroundProcessingSuspended()).thenReturn(false);

        WorkerClaim claim = WorkerClaim.builder()
                .taskKey("SWEEP:CREDIT_MATURATION")
                .claimToken("claim-tok-1")
                .fencingToken(1L)
                .build();
        when(leaseCoordinator.acquireJobLeaderLease(eq("SWEEP:CREDIT_MATURATION"), eq(WorkerType.CREDIT_MATURATION_SWEEP), any(Duration.class)))
                .thenReturn(Optional.of(claim));

        CreditMaturationSweepResultDto resultDto = CreditMaturationSweepResultDto.builder()
                .processedCount(10)
                .maturedCount(8)
                .skippedCount(1)
                .failedCount(1)
                .maturedAwardReferences(List.of("AWD-01", "AWD-02"))
                .build();
        when(creditLifecycleService.executeMaturationSweep(any(), isNull())).thenReturn(resultDto);

        WorkerExecutionSummaryDto summary = workerService.executeCoordinatedMaturationSweep(null);

        assertThat(summary.isLeaderAcquired()).isTrue();
        assertThat(summary.getProcessedCount()).isEqualTo(10);
        assertThat(summary.getSucceededCount()).isEqualTo(8);
        assertThat(summary.getFailedCount()).isEqualTo(1);
        verify(leaseCoordinator).completeClaim(claim);
    }

    @Test
    @DisplayName("executeCoordinatedMaturationSweep skips without claiming when emergency suspension is active")
    void testExecuteCoordinatedMaturationSweepSkipsWhenSuspended() {
        when(emergencyControlService.isBackgroundProcessingSuspended()).thenReturn(true);

        WorkerExecutionSummaryDto summary = workerService.executeCoordinatedMaturationSweep(null);

        assertThat(summary.isLeaderAcquired()).isFalse();
        assertThat(summary.getSkippedCount()).isEqualTo(1);
        assertThat(summary.getDetails()).contains("Suspended by emergency referral control");
        verifyNoInteractions(leaseCoordinator);
        verifyNoInteractions(creditLifecycleService);
    }

    @Test
    @DisplayName("executeCoordinatedMaturationSweep skips gracefully when leader lease held by another instance")
    void testExecuteCoordinatedMaturationSweepSkipsWhenLeaderHeld() {
        when(emergencyControlService.isBackgroundProcessingSuspended()).thenReturn(false);
        when(leaseCoordinator.acquireJobLeaderLease(eq("SWEEP:CREDIT_MATURATION"), eq(WorkerType.CREDIT_MATURATION_SWEEP), any(Duration.class)))
                .thenReturn(Optional.empty()); // Held by another instance

        WorkerExecutionSummaryDto summary = workerService.executeCoordinatedMaturationSweep(null);

        assertThat(summary.isLeaderAcquired()).isFalse();
        assertThat(summary.getSkippedCount()).isEqualTo(1);
        assertThat(summary.getDetails()).contains("Leader lease held by another instance");
        verifyNoInteractions(creditLifecycleService);
    }

    @Test
    @DisplayName("executeCoordinatedExpirationSweep acquires leader lease and calls creditLifecycleService")
    void testExecuteCoordinatedExpirationSweepSuccess() {
        when(emergencyControlService.isBackgroundProcessingSuspended()).thenReturn(false);

        WorkerClaim claim = WorkerClaim.builder()
                .taskKey("SWEEP:CREDIT_EXPIRATION")
                .claimToken("claim-tok-2")
                .fencingToken(1L)
                .build();
        when(leaseCoordinator.acquireJobLeaderLease(eq("SWEEP:CREDIT_EXPIRATION"), eq(WorkerType.CREDIT_EXPIRATION_SWEEP), any(Duration.class)))
                .thenReturn(Optional.of(claim));

        CreditExpirationSweepResultDto resultDto = CreditExpirationSweepResultDto.builder()
                .processedCount(5)
                .expiredCount(5)
                .skippedCount(0)
                .failedCount(0)
                .expiredAwardReferences(List.of("AWD-EXP-01"))
                .build();
        when(creditLifecycleService.executeExpirationSweep(any(), isNull())).thenReturn(resultDto);

        WorkerExecutionSummaryDto summary = workerService.executeCoordinatedExpirationSweep(null);

        assertThat(summary.isLeaderAcquired()).isTrue();
        assertThat(summary.getProcessedCount()).isEqualTo(5);
        assertThat(summary.getSucceededCount()).isEqualTo(5);
        verify(leaseCoordinator).completeClaim(claim);
    }

    @Test
    @DisplayName("executeCoordinatedReservationExpirationSweep acquires leader lease and calls reservationService")
    void testExecuteCoordinatedReservationSweepSuccess() {
        when(emergencyControlService.isBackgroundProcessingSuspended()).thenReturn(false);

        WorkerClaim claim = WorkerClaim.builder()
                .taskKey("SWEEP:RESERVATION_EXPIRATION")
                .claimToken("claim-tok-3")
                .fencingToken(1L)
                .build();
        when(leaseCoordinator.acquireJobLeaderLease(eq("SWEEP:RESERVATION_EXPIRATION"), eq(WorkerType.RESERVATION_EXPIRATION_SWEEP), any(Duration.class)))
                .thenReturn(Optional.of(claim));

        ReservationExpirationSweepResultDto resultDto = ReservationExpirationSweepResultDto.builder()
                .processedCount(12)
                .releasedCount(12)
                .failedCount(0)
                .releasedReservationReferences(List.of("RES-01", "RES-02"))
                .build();
        when(reservationService.sweepExpiredReservations(eq(50), isNull())).thenReturn(resultDto);

        WorkerExecutionSummaryDto summary = workerService.executeCoordinatedReservationExpirationSweep(50);

        assertThat(summary.isLeaderAcquired()).isTrue();
        assertThat(summary.getSucceededCount()).isEqualTo(12);
        verify(leaseCoordinator).completeClaim(claim);
    }

    @Test
    @DisplayName("executeCoordinatedRewardMaturationBatch acquires leader lease and calls rewardMaturationService")
    void testExecuteCoordinatedRewardMaturationBatchSuccess() {
        when(emergencyControlService.isBackgroundProcessingSuspended()).thenReturn(false);

        WorkerClaim claim = WorkerClaim.builder()
                .taskKey("SWEEP:REWARD_MATURATION")
                .claimToken("claim-tok-4")
                .fencingToken(1L)
                .build();
        when(leaseCoordinator.acquireJobLeaderLease(eq("SWEEP:REWARD_MATURATION"), eq(WorkerType.REWARD_MATURATION_BATCH), any(Duration.class)))
                .thenReturn(Optional.of(claim));

        BatchMaturationExecutionSummaryDto resultDto = BatchMaturationExecutionSummaryDto.builder()
                .totalDiscovered(20)
                .totalEvaluated(20)
                .totalMatured(18)
                .totalHeldOrDeferred(1)
                .totalDisqualified(1)
                .totalFailed(0)
                .build();
        when(rewardMaturationService.executeScheduledMaturationRun(eq(50))).thenReturn(resultDto);

        WorkerExecutionSummaryDto summary = workerService.executeCoordinatedRewardMaturationBatch(50);

        assertThat(summary.isLeaderAcquired()).isTrue();
        assertThat(summary.getProcessedCount()).isEqualTo(20);
        assertThat(summary.getSucceededCount()).isEqualTo(18);
        verify(leaseCoordinator).completeClaim(claim);
    }

    @Test
    @DisplayName("recoverAbandonedWorkerLeases delegates directly to leaseCoordinator")
    void testRecoverAbandonedWorkerLeases() {
        when(leaseCoordinator.recoverExpiredLeases()).thenReturn(7);

        int count = workerService.recoverAbandonedWorkerLeases();

        assertThat(count).isEqualTo(7);
        verify(leaseCoordinator).recoverExpiredLeases();
    }
}

