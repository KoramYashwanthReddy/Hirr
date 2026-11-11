package com.hyrrapp.modules.referral.workers;

import com.hyrrapp.modules.referral.workers.config.WorkerCoordinationProperties;
import com.hyrrapp.modules.referral.workers.entity.WorkerTaskLeaseEntity;
import com.hyrrapp.modules.referral.workers.enums.WorkerTaskStatus;
import com.hyrrapp.modules.referral.workers.enums.WorkerType;
import com.hyrrapp.modules.referral.workers.exception.StaleWorkerClaimException;
import com.hyrrapp.modules.referral.workers.model.WorkerClaim;
import com.hyrrapp.modules.referral.workers.model.WorkerLeaseMetricsDto;
import com.hyrrapp.modules.referral.workers.repository.WorkerTaskLeaseRepository;
import com.hyrrapp.modules.referral.workers.service.WorkerLeaseCoordinator;
import com.hyrrapp.modules.referral.workers.service.impl.WorkerLeaseCoordinatorImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 93: Worker Lease Coordinator Unit Tests")
class WorkerLeaseCoordinatorTest {

    @Mock
    private WorkerTaskLeaseRepository leaseRepository;

    private WorkerCoordinationProperties properties;
    private WorkerLeaseCoordinator coordinator;

    @BeforeEach
    void setUp() {
        properties = new WorkerCoordinationProperties();
        properties.setEnabled(true);
        properties.setInstanceId("instance-test-01");
        properties.setLeaderLeaseSeconds(300);
        properties.setDefaultLeaseSeconds(60);
        properties.setMaxRetryAttempts(3);
        properties.setInitialBackoffSeconds(5);
        properties.setMaxBackoffSeconds(60);

        coordinator = new WorkerLeaseCoordinatorImpl(leaseRepository, properties);
    }

    @Test
    @DisplayName("Acquire new job leader lease when no previous lease exists")
    void testAcquireNewJobLeaderLease() {
        String jobKey = "SWEEP:CREDIT_MATURATION";
        when(leaseRepository.findWithLockByTaskKey(jobKey)).thenReturn(Optional.empty());

        when(leaseRepository.saveAndFlush(any(WorkerTaskLeaseEntity.class)))
                .thenAnswer(inv -> {
                    WorkerTaskLeaseEntity e = inv.getArgument(0);
                    e.setId(100L);
                    return e;
                });

        Optional<WorkerClaim> claimOpt = coordinator.acquireJobLeaderLease(
                jobKey, WorkerType.CREDIT_MATURATION_SWEEP, Duration.ofMinutes(5)
        );

        assertThat(claimOpt).isPresent();
        WorkerClaim claim = claimOpt.get();
        assertThat(claim.getTaskKey()).isEqualTo(jobKey);
        assertThat(claim.getOwnerInstanceId()).isEqualTo("instance-test-01");
        assertThat(claim.getFencingToken()).isEqualTo(1L);
        assertThat(claim.getClaimToken()).isNotBlank();
    }

    @Test
    @DisplayName("Reject overlapping job leader lease when actively held by another instance")
    void testRejectOverlappingActiveLease() {
        String jobKey = "SWEEP:CREDIT_MATURATION";
        LocalDateTime futureExpiry = LocalDateTime.now().plusMinutes(4);

        WorkerTaskLeaseEntity activeEntity = WorkerTaskLeaseEntity.builder()
                .id(100L)
                .taskKey(jobKey)
                .workerType(WorkerType.CREDIT_MATURATION_SWEEP)
                .status(WorkerTaskStatus.CLAIMED)
                .ownerInstanceId("other-instance-99")
                .claimToken("token-99")
                .fencingToken(1L)
                .leaseExpiresAt(futureExpiry)
                .build();

        when(leaseRepository.findWithLockByTaskKey(jobKey)).thenReturn(Optional.of(activeEntity));

        Optional<WorkerClaim> claimOpt = coordinator.acquireJobLeaderLease(
                jobKey, WorkerType.CREDIT_MATURATION_SWEEP, Duration.ofMinutes(5)
        );

        assertThat(claimOpt).isEmpty();
        verify(leaseRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Acquire expired leader lease and increment fencing token")
    void testAcquireExpiredLeaderLeaseIncrementsFencingToken() {
        String jobKey = "SWEEP:CREDIT_MATURATION";
        LocalDateTime pastExpiry = LocalDateTime.now().minusMinutes(2);

        WorkerTaskLeaseEntity expiredEntity = WorkerTaskLeaseEntity.builder()
                .id(100L)
                .taskKey(jobKey)
                .workerType(WorkerType.CREDIT_MATURATION_SWEEP)
                .status(WorkerTaskStatus.CLAIMED)
                .ownerInstanceId("crashed-instance-42")
                .claimToken("token-old")
                .fencingToken(3L)
                .attemptCount(1)
                .leaseExpiresAt(pastExpiry)
                .build();

        when(leaseRepository.findWithLockByTaskKey(jobKey)).thenReturn(Optional.of(expiredEntity));
        when(leaseRepository.saveAndFlush(any(WorkerTaskLeaseEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        Optional<WorkerClaim> claimOpt = coordinator.acquireJobLeaderLease(
                jobKey, WorkerType.CREDIT_MATURATION_SWEEP, Duration.ofMinutes(5)
        );

        assertThat(claimOpt).isPresent();
        WorkerClaim claim = claimOpt.get();
        assertThat(claim.getOwnerInstanceId()).isEqualTo("instance-test-01");
        assertThat(claim.getFencingToken()).isEqualTo(4L); // 3L + 1
        assertThat(expiredEntity.getStatus()).isEqualTo(WorkerTaskStatus.CLAIMED);
    }

    @Test
    @DisplayName("completeClaim succeeds when fencing token and claim token match")
    void testCompleteClaimSuccess() {
        String taskKey = "TASK:AWD-1001";
        WorkerClaim claim = WorkerClaim.builder()
                .leaseId(50L)
                .taskKey(taskKey)
                .claimToken("valid-token")
                .fencingToken(5L)
                .ownerInstanceId("instance-test-01")
                .build();

        WorkerTaskLeaseEntity entity = WorkerTaskLeaseEntity.builder()
                .id(50L)
                .taskKey(taskKey)
                .status(WorkerTaskStatus.CLAIMED)
                .claimToken("valid-token")
                .fencingToken(5L)
                .ownerInstanceId("instance-test-01")
                .build();

        when(leaseRepository.findWithLockByTaskKey(taskKey)).thenReturn(Optional.of(entity));

        coordinator.completeClaim(claim);

        assertThat(entity.getStatus()).isEqualTo(WorkerTaskStatus.SUCCEEDED);
        assertThat(entity.getCompletedAt()).isNotNull();
        assertThat(entity.getClaimToken()).isNull();
        verify(leaseRepository).saveAndFlush(entity);
    }

    @Test
    @DisplayName("completeClaim throws StaleWorkerClaimException when fencing token is lower than authoritative state")
    void testCompleteClaimThrowsOnStaleFencingToken() {
        String taskKey = "TASK:AWD-1001";
        WorkerClaim staleClaim = WorkerClaim.builder()
                .leaseId(50L)
                .taskKey(taskKey)
                .claimToken("stale-token")
                .fencingToken(2L) // Worker held fencing token 2
                .ownerInstanceId("instance-test-01")
                .build();

        WorkerTaskLeaseEntity newerEntity = WorkerTaskLeaseEntity.builder()
                .id(50L)
                .taskKey(taskKey)
                .status(WorkerTaskStatus.CLAIMED)
                .claimToken("newer-token")
                .fencingToken(3L) // Another worker already reclaimed and moved to 3
                .ownerInstanceId("instance-test-02")
                .build();

        when(leaseRepository.findWithLockByTaskKey(taskKey)).thenReturn(Optional.of(newerEntity));

        assertThatThrownBy(() -> coordinator.completeClaim(staleClaim))
                .isInstanceOf(StaleWorkerClaimException.class)
                .hasMessageContaining("is stale");

        assertThat(newerEntity.getStatus()).isEqualTo(WorkerTaskStatus.CLAIMED); // Not changed to SUCCEEDED
    }

    @Test
    @DisplayName("failClaim with transient error moves to RETRY_WAIT with exponential backoff")
    void testFailClaimTransientErrorSchedulesRetry() {
        String taskKey = "TASK:AWD-1002";
        WorkerClaim claim = WorkerClaim.builder()
                .taskKey(taskKey)
                .claimToken("tok-1")
                .fencingToken(1L)
                .build();

        WorkerTaskLeaseEntity entity = WorkerTaskLeaseEntity.builder()
                .taskKey(taskKey)
                .status(WorkerTaskStatus.CLAIMED)
                .fencingToken(1L)
                .attemptCount(1)
                .maxAttempts(3)
                .build();

        when(leaseRepository.findWithLockByTaskKey(taskKey)).thenReturn(Optional.of(entity));

        coordinator.failClaim(claim, new RuntimeException("Database timeout"), true);

        assertThat(entity.getStatus()).isEqualTo(WorkerTaskStatus.RETRY_WAIT);
        assertThat(entity.getNextRetryAt()).isNotNull();
        assertThat(entity.getLastErrorCategory()).isEqualTo("TRANSIENT_FAILURE");
        assertThat(entity.getLastErrorMessage()).contains("Database timeout");
    }

    @Test
    @DisplayName("failClaim moves to DEAD_LETTER when max attempts are reached")
    void testFailClaimMovesToDeadLetterOnMaxAttempts() {
        String taskKey = "TASK:AWD-1003";
        WorkerClaim claim = WorkerClaim.builder()
                .taskKey(taskKey)
                .claimToken("tok-1")
                .fencingToken(1L)
                .build();

        WorkerTaskLeaseEntity entity = WorkerTaskLeaseEntity.builder()
                .taskKey(taskKey)
                .status(WorkerTaskStatus.CLAIMED)
                .fencingToken(1L)
                .attemptCount(3) // 3 out of 3 attempts
                .maxAttempts(3)
                .build();

        when(leaseRepository.findWithLockByTaskKey(taskKey)).thenReturn(Optional.of(entity));

        coordinator.failClaim(claim, new RuntimeException("Final failure"), true);

        assertThat(entity.getStatus()).isEqualTo(WorkerTaskStatus.DEAD_LETTER);
        assertThat(entity.getLastErrorCategory()).isEqualTo("MAX_ATTEMPTS_EXCEEDED");
    }

    @Test
    @DisplayName("recoverExpiredLeases reclaims expired claims and increments fencing tokens")
    void testRecoverExpiredLeases() {
        WorkerTaskLeaseEntity expired1 = WorkerTaskLeaseEntity.builder()
                .taskKey("TASK:EXP-1")
                .status(WorkerTaskStatus.CLAIMED)
                .fencingToken(1L)
                .attemptCount(1)
                .maxAttempts(3)
                .leaseExpiresAt(LocalDateTime.now().minusMinutes(5))
                .build();

        WorkerTaskLeaseEntity expired2 = WorkerTaskLeaseEntity.builder()
                .taskKey("TASK:EXP-2")
                .status(WorkerTaskStatus.CLAIMED)
                .fencingToken(2L)
                .attemptCount(3) // Will exceed max attempts
                .maxAttempts(3)
                .leaseExpiresAt(LocalDateTime.now().minusMinutes(5))
                .build();

        when(leaseRepository.findByStatusAndLeaseExpiresAtBefore(eq(WorkerTaskStatus.CLAIMED), any(LocalDateTime.class)))
                .thenReturn(List.of(expired1, expired2));

        int recovered = coordinator.recoverExpiredLeases();

        assertThat(recovered).isEqualTo(2);
        assertThat(expired1.getStatus()).isEqualTo(WorkerTaskStatus.RETRY_WAIT);
        assertThat(expired1.getFencingToken()).isEqualTo(2L); // Incremented

        assertThat(expired2.getStatus()).isEqualTo(WorkerTaskStatus.DEAD_LETTER);
        assertThat(expired2.getFencingToken()).isEqualTo(3L); // Incremented
    }

    @Test
    @DisplayName("getMetrics returns accurate count across lease states")
    void testGetMetrics() {
        when(leaseRepository.countByStatus(WorkerTaskStatus.READY)).thenReturn(10L);
        when(leaseRepository.countByStatus(WorkerTaskStatus.CLAIMED)).thenReturn(2L);
        when(leaseRepository.countByStatus(WorkerTaskStatus.SUCCEEDED)).thenReturn(500L);
        when(leaseRepository.countByStatus(WorkerTaskStatus.RETRY_WAIT)).thenReturn(3L);
        when(leaseRepository.countByStatus(WorkerTaskStatus.DEAD_LETTER)).thenReturn(1L);
        when(leaseRepository.countByStatus(WorkerTaskStatus.SUSPENDED)).thenReturn(0L);

        WorkerLeaseMetricsDto metrics = coordinator.getMetrics();

        assertThat(metrics.getReadyCount()).isEqualTo(10L);
        assertThat(metrics.getClaimedCount()).isEqualTo(2L);
        assertThat(metrics.getSucceededCount()).isEqualTo(500L);
        assertThat(metrics.getRetryWaitCount()).isEqualTo(3L);
        assertThat(metrics.getDeadLetterCount()).isEqualTo(1L);
        assertThat(metrics.getActiveInstanceId()).isEqualTo("instance-test-01");
    }
}

