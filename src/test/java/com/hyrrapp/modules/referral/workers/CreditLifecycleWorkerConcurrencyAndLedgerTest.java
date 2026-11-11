package com.hyrrapp.modules.referral.workers;

import com.hyrrapp.modules.referral.credits.dto.CreditMaturationSweepResultDto;
import com.hyrrapp.modules.referral.credits.service.HirrCreditLifecycleService;
import com.hyrrapp.modules.referral.credits.service.HirrCreditReservationService;
import com.hyrrapp.modules.referral.maturation.service.ReferralRewardMaturationService;
import com.hyrrapp.modules.referral.superadmin.killswitch.service.ReferralEmergencyControlService;
import com.hyrrapp.modules.referral.workers.config.WorkerCoordinationProperties;
import com.hyrrapp.modules.referral.workers.entity.WorkerTaskLeaseEntity;
import com.hyrrapp.modules.referral.workers.enums.WorkerTaskStatus;
import com.hyrrapp.modules.referral.workers.enums.WorkerType;
import com.hyrrapp.modules.referral.workers.exception.StaleWorkerClaimException;
import com.hyrrapp.modules.referral.workers.model.WorkerClaim;
import com.hyrrapp.modules.referral.workers.model.WorkerExecutionSummaryDto;
import com.hyrrapp.modules.referral.workers.repository.WorkerTaskLeaseRepository;
import com.hyrrapp.modules.referral.workers.service.ReliableCreditLifecycleWorkerService;
import com.hyrrapp.modules.referral.workers.service.WorkerLeaseCoordinator;
import com.hyrrapp.modules.referral.workers.service.impl.ReliableCreditLifecycleWorkerServiceImpl;
import com.hyrrapp.modules.referral.workers.service.impl.WorkerLeaseCoordinatorImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 93: Credit Lifecycle Worker Concurrency & Financial Integrity Tests")
class CreditLifecycleWorkerConcurrencyAndLedgerTest {

    @Mock
    private WorkerTaskLeaseRepository leaseRepository;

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

    private WorkerLeaseCoordinator coordinator;
    private ReliableCreditLifecycleWorkerService workerService;
    private WorkerCoordinationProperties properties;

    @BeforeEach
    void setUp() {
        properties = new WorkerCoordinationProperties();
        properties.setEnabled(true);
        properties.setInstanceId("node-primary-01");
        properties.setLeaderLeaseSeconds(300);
        properties.setDefaultLeaseSeconds(60);

        lenient().when(emergencyControlServiceProvider.getIfAvailable()).thenReturn(emergencyControlService);

        coordinator = new WorkerLeaseCoordinatorImpl(leaseRepository, properties);
        workerService = new ReliableCreditLifecycleWorkerServiceImpl(
                coordinator,
                creditLifecycleService,
                reservationService,
                rewardMaturationService,
                emergencyControlServiceProvider,
                properties
        );
    }

    @Test
    @DisplayName("Overlapping scheduled sweeps on multiple instances: only one leader executes and ledger is updated once")
    void testOverlappingScheduledSweepsMutualExclusion() {
        when(emergencyControlService.isBackgroundProcessingSuspended()).thenReturn(false);

        String jobKey = "SWEEP:CREDIT_MATURATION";
        AtomicInteger simulatedLedgerPostings = new AtomicInteger(0);

        // First instance attempts claim: no record exists yet
        when(leaseRepository.findWithLockByTaskKey(jobKey)).thenReturn(Optional.empty());
        when(leaseRepository.saveAndFlush(any(WorkerTaskLeaseEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        CreditMaturationSweepResultDto domainResult = CreditMaturationSweepResultDto.builder()
                .processedCount(10)
                .maturedCount(10)
                .totalCreditsMatured(BigDecimal.valueOf(1000))
                .maturedAwardReferences(List.of("AWD-1", "AWD-2"))
                .build();

        when(creditLifecycleService.executeMaturationSweep(any(), isNull())).thenAnswer(inv -> {
            simulatedLedgerPostings.addAndGet(10);
            return domainResult;
        });

        // 1. Instance 1 executes scheduled sweep
        WorkerExecutionSummaryDto summaryInstance1 = workerService.executeCoordinatedMaturationSweep(null);

        assertThat(summaryInstance1.isLeaderAcquired()).isTrue();
        assertThat(summaryInstance1.getSucceededCount()).isEqualTo(10);
        assertThat(simulatedLedgerPostings.get()).isEqualTo(10);

        // 2. Instance 2 simultaneously runs scheduled sweep: jobKey is actively locked by Instance 1
        WorkerTaskLeaseEntity activeLease = WorkerTaskLeaseEntity.builder()
                .taskKey(jobKey)
                .status(WorkerTaskStatus.CLAIMED)
                .ownerInstanceId("node-primary-01")
                .claimToken("tok-active")
                .fencingToken(1L)
                .leaseExpiresAt(LocalDateTime.now().plusMinutes(4))
                .build();
        when(leaseRepository.findWithLockByTaskKey(jobKey)).thenReturn(Optional.of(activeLease));

        WorkerExecutionSummaryDto summaryInstance2 = workerService.executeCoordinatedMaturationSweep(null);

        assertThat(summaryInstance2.isLeaderAcquired()).isFalse();
        assertThat(summaryInstance2.getSkippedCount()).isEqualTo(1);
        assertThat(summaryInstance2.getDetails()).contains("Leader lease held by another instance");

        // Financial invariant: Ledger postings must strictly remain 10, never duplicated to 20!
        assertThat(simulatedLedgerPostings.get()).isEqualTo(10);
        verify(creditLifecycleService, times(1)).executeMaturationSweep(any(), isNull());
    }

    @Test
    @DisplayName("Crash recovery: expired lease reclaimed with higher fencing token rejects stale worker completion")
    void testCrashRecoveryAndStaleWorkerFencingProtection() {
        String taskKey = "TASK:AWD-8888";

        // Instance 1 initially claimed task with fencing token 1
        WorkerClaim initialClaim = WorkerClaim.builder()
                .taskKey(taskKey)
                .claimToken("initial-tok")
                .fencingToken(1L)
                .ownerInstanceId("instance-crashed")
                .build();

        // While Instance 1 hung/crashed, its lease expired. Coordinator reclaims it:
        WorkerTaskLeaseEntity reclaimedEntity = WorkerTaskLeaseEntity.builder()
                .taskKey(taskKey)
                .status(WorkerTaskStatus.CLAIMED)
                .claimToken("new-worker-tok")
                .fencingToken(2L) // Increment to 2
                .ownerInstanceId("instance-recovered")
                .leaseExpiresAt(LocalDateTime.now().plusMinutes(5))
                .build();

        when(leaseRepository.findWithLockByTaskKey(taskKey)).thenReturn(Optional.of(reclaimedEntity));

        // Stale Instance 1 wakes up and tries to complete write with fencing token 1
        assertThatThrownBy(() -> coordinator.completeClaim(initialClaim))
                .isInstanceOf(StaleWorkerClaimException.class)
                .hasMessageContaining("is stale");

        // Authoritative state remains untouched by stale write
        assertThat(reclaimedEntity.getFencingToken()).isEqualTo(2L);
        assertThat(reclaimedEntity.getOwnerInstanceId()).isEqualTo("instance-recovered");
    }

    @Test
    @DisplayName("Emergency control kill-switch completely prevents credit mutations before worker lease")
    void testEmergencyControlPreventsCreditMutations() {
        when(emergencyControlService.isBackgroundProcessingSuspended()).thenReturn(true);

        WorkerExecutionSummaryDto summary = workerService.executeCoordinatedMaturationSweep(null);

        assertThat(summary.isLeaderAcquired()).isFalse();
        assertThat(summary.getSkippedCount()).isEqualTo(1);
        assertThat(summary.getDetails()).contains("Suspended by emergency referral control");

        verifyNoInteractions(creditLifecycleService);
        verifyNoInteractions(leaseRepository);
    }
}

