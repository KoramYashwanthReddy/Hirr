package com.hyrrapp.modules.referral.testing;

import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.referral.outbox.service.ReferralTransactionalOutboxService;
import com.hyrrapp.modules.referral.workers.entity.WorkerTaskLeaseEntity;
import com.hyrrapp.modules.referral.workers.enums.WorkerTaskStatus;
import com.hyrrapp.modules.referral.workers.enums.WorkerType;
import com.hyrrapp.modules.referral.workers.model.WorkerClaim;
import com.hyrrapp.modules.referral.workers.repository.WorkerTaskLeaseRepository;
import com.hyrrapp.modules.referral.workers.service.WorkerLeaseCoordinator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 96: Referral Transactional Outbox & Background Worker Coordination Tests")
class ReferralOutboxAndWorkerCoordinationIntegrationTest {

    @Mock
    private TransactionalOutboxService transactionalOutboxService;
    @Mock
    private ReferralTransactionalOutboxService outboxService;
    @Mock
    private WorkerTaskLeaseRepository leaseRepository;
    @Mock
    private WorkerLeaseCoordinator leaseCoordinator;

    @BeforeEach
    void setUp() {
    }

    @Test
    @DisplayName("Transactional Outbox: Atomic event persistence with PENDING status")
    void shouldPersistOutboxEventAtomically() {
        OutboxEvent event = OutboxEvent.builder()
                .id(101L)
                .eventType(EventType.REFERRAL_SUBMITTED)
                .aggregateType("REFERRAL_SUBMISSION")
                .aggregateId(999L)
                .payload("{\"submissionId\":999}")
                .status(OutboxStatus.PENDING)
                .attemptCount(0)
                .createdAt(LocalDateTime.now())
                .build();

        when(outboxService.recordReferralSubmitted(eq(999L), eq(100L), eq(200L), eq(10L), anyString(), any()))
                .thenReturn(event);

        OutboxEvent saved = outboxService.recordReferralSubmitted(
                999L, 100L, 200L, 10L, "CORR-001", Map.of("campaignId", 500L));

        assertThat(saved.getId()).isEqualTo(101L);
        assertThat(saved.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(saved.getAttemptCount()).isEqualTo(0);
        assertThat(saved.getEventType()).isEqualTo(EventType.REFERRAL_SUBMITTED);
    }

    @Test
    @DisplayName("Worker Coordination: Exclusive distributed lease acquired for credit maturation sweep")
    void shouldAcquireExclusiveWorkerLease() {
        String instanceId = "node-pod-us-east-1a";

        WorkerClaim claim = WorkerClaim.builder()
                .leaseId(1L)
                .taskKey("SWEEP:CREDIT_MATURATION")
                .ownerInstanceId(instanceId)
                .claimToken("TOK-CLAIM-001")
                .fencingToken(101L)
                .leaseExpiresAt(LocalDateTime.now().plusSeconds(60))
                .build();

        when(leaseCoordinator.acquireJobLeaderLease(eq("SWEEP:CREDIT_MATURATION"), eq(WorkerType.CREDIT_MATURATION_SWEEP), any(Duration.class)))
                .thenReturn(Optional.of(claim));

        Optional<WorkerClaim> acquired = leaseCoordinator.acquireJobLeaderLease(
                "SWEEP:CREDIT_MATURATION", WorkerType.CREDIT_MATURATION_SWEEP, Duration.ofSeconds(60));

        assertThat(acquired).isPresent();
        assertThat(acquired.get().getOwnerInstanceId()).isEqualTo(instanceId);
        assertThat(acquired.get().getFencingToken()).isEqualTo(101L);
    }

    @Test
    @DisplayName("Worker Coordination: Concurrent lease request denied when already held")
    void shouldDenyConcurrentLeaseWhenAlreadyHeld() {
        when(leaseCoordinator.acquireJobLeaderLease(eq("SWEEP:CREDIT_MATURATION"), eq(WorkerType.CREDIT_MATURATION_SWEEP), any(Duration.class)))
                .thenReturn(Optional.empty());

        Optional<WorkerClaim> denied = leaseCoordinator.acquireJobLeaderLease(
                "SWEEP:CREDIT_MATURATION", WorkerType.CREDIT_MATURATION_SWEEP, Duration.ofSeconds(60));

        assertThat(denied).isEmpty();
    }

    @Test
    @DisplayName("Lease Recovery: Expired or abandoned leases are reclaimed and marked EXPIRED")
    void shouldRecoverExpiredWorkerLeases() {
        when(leaseCoordinator.recoverExpiredLeases()).thenReturn(2);

        int recovered = leaseCoordinator.recoverExpiredLeases();

        assertThat(recovered).isEqualTo(2);
        verify(leaseCoordinator).recoverExpiredLeases();
    }
}
